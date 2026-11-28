# Interview-Leitfaden: 5-Minuten Live-Demo (LfSt Bayern - ID 244)

**Termin:** 30.11.2026, 08:00 Uhr (Online-Vorstellungsgespräch)  
**Stelle:** IT-Mitarbeiter im Fachverfahrensbetrieb Steuer - ID 244 (Bayerisches Landesamt für Steuern, Nürnberg)  
**Zweck:** Praxisnachweis für **JBoss/EAP-Anwendungssicherheit**, **Containerbetrieb unter OpenShift/Kubernetes** und **Monitoring der Betriebsbereitschaft** — gezeigt an zwei bewusst getrennten Varianten: **OSS-Track** (WildFly, lokal per Compose) und **Red-Hat-Track** (JBoss EAP 8, k3s-Staging + MicroShift-Prod).

---

## 0. Zwei Varianten — die ehrliche Rahmung (vor dem Bildschirmteilen klar haben)

| | OSS-Track | Red-Hat-Track |
|---|---|---|
| Image | WildFly 31 (`app/Containerfile`, Tag `:oss`) | JBoss EAP 8 (`app/Containerfile.eap8`, Tag `:1.0.0`) |
| Laufzeit | lokal per `docker-compose.demo.yml` | k3s Staging `.27` + MicroShift Lenovo `.31` |
| Härtung | dasselbe Skript (`app/hardening/harden-standalone.cli`) | dasselbe Skript |
| Zweck | schnelle lokale Offline-Builds, Upstream-Vergleich | das, was im Cluster läuft (= Demo) |

Satz dazu: *„WildFly ist der Upstream, aus dem Red Hat EAP baut — ich fahre beide, damit ich Unterschiede sehe. Im Cluster läuft überall dasselbe EAP-Artefakt, Staging wie Prod."*

## 1. Vorbereitung 15 Minuten vor Gesprächsbeginn (07:45 Uhr)

Tunnel aufmachen (demo-stabil, nur localhost):

```nu
ssh -f -N -L 8080:10.43.57.39:8080 opsadmin@192.168.178.27
ssh -f -N -L 8081:10.43.61.74:8080 root@192.168.178.31
```

Vier Browser-Tabs in genau dieser Reihenfolge:

1. **Tab 1 (Architektur & Konzepte):** `README.md` + `docs/betriebskonzept.md`.
2. **Tab 2 (Anwendungssicherheit EAP & Kubernetes):** `app/hardening/harden-standalone.cli` + `k8s/deployment.yaml` + `k8s/rbac.yaml`.
3. **Tab 3 (Live-Endpunkte):** `http://localhost:8080/api/info` (Staging, k3s) + `http://localhost:8081/api/info` (Prod, MicroShift).
4. **Tab 4 (Monitoring):** `ops/monitoring/alerts.yml` + live `/health/ready` (z. B. `http://localhost:8080` braucht Management-Port — per SSH-Tunnel auf 9990 oder `kubectl exec`-curl; ersatzweise Alert-Regeln zeigen).

Prüfung: Beide `/api/info` antworten `tariffYear: "2026"`, Runtime „Red Hat JBoss EAP 8.0".

## 2. Der Einstiegssatz im Gespräch

> *„Im produktiven Alltag bei Key-Work lag mein Schwerpunkt auf Proxmox-Virtualisierung, Linux, Infrastructure as Code mit Terraform und Ansible sowie Java/Spring. JBoss EAP und OpenShift hatte ich dort nicht im Produktivbetrieb. Weil diese Punkte für Ihre Stelle zentral sind, habe ich mir zur Vorbereitung eine Referenzumgebung für ein Steuer-Fachverfahren aufgebaut: Staging auf meinem Proxmox-Server zu Hause, Produktion auf einem gehärteten RHEL-Server mit MicroShift — demselben Service, demselben Image auf beiden. Wenn Sie möchten, zeige ich Ihnen in vier Minuten meinen Bildschirm."*

## 3. Das 5-Minuten-Storyboard

### Minute 0:00 - 1:00 | Tab 1: Architektur (Anforderungen 1, 2, 5, 7)

- **Zeigen:** `README.md` (Diagramm).
- **Sagen:**
  - *„Zweistufig: Proxmox zu Hause mit Staging-VM und eigenem CI-Runner, Produktion auf einem Lenovo mit RHEL 9 und MicroShift — per PXE-Kickstart vollautomatisch installiert und bei Red Hat registriert."*
  - *„Ich fahre bewusst zwei Varianten: WildFly als OSS-Referenz lokal, JBoss EAP im Cluster. Das Artefakt ist überall identisch — Staging und Prod laufen nachweislich dasselbe."*

### Minute 1:00 - 2:15 | Tab 2: Anwendungssicherheit (Anforderungen 4, 8)

- **Zeigen:** `app/hardening/harden-standalone.cli`, `k8s/deployment.yaml`, `k8s/rbac.yaml`.
- **Sagen:**
  - *„Die Härtung steckt nicht in Hand-XML, sondern in einem JBoss-CLI-Skript zur Build-Zeit: Welcome-Content raus, Server-Header aus, Deployment-Scanner aus — immutable Artifact."*
  - *„Im Cluster: Non-Root UID 10001, eigene ServiceAccount, OpenShift-SCC nonroot-v2 per RoleBinding, alle Capabilities entzogen. Eine ehrliche Ausnahme dokumentiere ich auch: Das Root-Dateisystem ist beschreibbar, weil EAP seine History persistiert — dafür liegt ein eigenes History-Volume daneben."*
  - *„Gelernt habe ich dabei: `anyuid` plus `seccompProfile` beißt sich (Red-Hat-KB), `nonroot-v2` passt exakt zu unserer Spec."*

### Minute 2:15 - 3:30 | Tab 3: Unterbrechungsfreies Release (Anforderungen 1, 2, 6)

- **Zeigen:** Beide `/api/info`-Tabs (2026), dann live:
  ```sh
  kubectl -n fachverfahren-steuer set env deployment/steuer-pruefdienst APP_TARIFF_YEAR=2027
  kubectl -n fachverfahren-steuer rollout status deployment/steuer-pruefdienst
  ```
  Danach beide Tabs neu laden (Staging zuerst umstellen, Prod folgt — oder umgekehrt, Reihenfolge ansagen).
- **Sagen:**
  - *„Steuerjahrwechsel ohne Stillstand: Env ändern, Rolling Update, Kubernetes schaltet erst um, wenn `/health/ready` grün ist."*
  - *„Danach prüft `verify-readiness.sh` den Endpunkt fachlich — schlägt er fehl, geht's per `rollout undo` zurück."*

### Minute 3:30 - 5:00 | Tab 4: Monitoring (Anforderungen 3, 5, 6)

- **Zeigen:** `alerts.yml` + ein live `curl` auf `/health/ready`.
- **Sagen:**
  - *„Prometheus liest Health und Metriken vom Management-Port, drei Alarmregeln liegen im Repo: Readiness-Ausfall, HTTP-5xx, JVM-Heap über 85 Prozent."*
  - *„Für die Zusammenarbeit heißt das: klare Verträge — `/health/ready` für den Betrieb, `/metrics` für die Überwachung, ConfigMaps für die Fachlichkeit."*

## 4. Rückfallplan (kein Screen-Sharing)

> *„Kein Problem, in drei Sätzen: Ich habe ein Steuer-Fachverfahren als EAP-Container gebaut — Härtung per JBoss-CLI zur Build-Zeit, Non-Root mit OpenShift-SCC. Dasselbe Image läuft auf k3s-Staging und MicroShift-Prod, nachweislich identisch per API-Antwort. Releases laufen per Rolling Update mit Health-Gates und fachlichem Readiness-Check, daneben eine WildFly-OSS-Variante für den Upstream-Vergleich."*

## 5. Spickzettel für Nachfragen

- **„Warum ist das Root-Dateisystem nicht read-only?"**
  - *„Weil EAP seine `standalone_xml_history` zur Laufzeit schreibt. Statt das zu verbiegen, liegt ein eigenes leeres Volume daneben — dokumentierter Kompromiss, kein Versehen."*
- **„Warum UID 10001 hart statt OpenShift-Arbitrary-UID?"**
  - *„Probiert — die zugewiesene UID stirbt mit `setgroups`-Fehler auf diesem Node. 10001 + Gruppe 0 erfüllt `nonroot-v2` exakt und läuft auf k3s wie MicroShift."*
- **„Warum überall dasselbe Image?"**
  - *„Damit Staging-Aussagen über Prod gelten. Umgebungen unterscheiden sich per Config, nicht per Artefakt — das ist der ganze Sinn."*
- **„Liveness vs. Readiness?"**
  - *„Live (`/health/live`): Prozess hängt? → Neustart. Ready (`/health/ready`): Fachverfahren geladen? → sonst raus aus dem Loadbalancer, ohne Kill."*
- **„Warum Gruppe 0 bei Non-Root?"**
  - *„OpenShift-Standard: beliebige UID, immer Gruppe 0. Verzeichnisse gruppen-schreibbar → läuft überall."*
