# Interview-Leitfaden: 5-Minuten Live-Demo (LfSt Bayern - ID 244)

**Termin:** 30.11.2026, 08:00 Uhr (Online-Vorstellungsgespräch)  
**Stelle:** IT-Mitarbeiter im Fachverfahrensbetrieb Steuer - ID 244 (Bayerisches Landesamt für Steuern, Nürnberg)  
**Zweck:** Praxisnachweis für **Build-/Test-/Deployment-Automatisierung (CI/CD)**, **JBoss/EAP-Anwendungssicherheit**, **Containerbetrieb unter OpenShift/Kubernetes** und **Monitoring der Betriebsbereitschaft** — gezeigt an zwei bewusst getrennten Varianten: **OSS-Track** (WildFly, lokal per Compose) und **Red-Hat-Track** (JBoss EAP 8, Quay-Registry + Flux-GitOps auf MicroShift-Staging und -Prod).

---

## 0. Zwei Varianten — die ehrliche Rahmung (vor dem Bildschirmteilen klar haben)

| | OSS-Track | Red-Hat-Track |
|---|---|---|
| Image | WildFly 31 (`app/Containerfile`, Tag `:oss`) | JBoss EAP 8 (`app/Containerfile.eap8`, immutable Tags `sha-*` + `ci` in Quay `.30:8080`) |
| Laufzeit | lokal per `docker-compose.demo.yml` | MicroShift Dell-VM `.37` = Staging (Flux, folgt `ci`) + MicroShift Lenovo `.31` = Prod (Flux, gepinnter `sha-*`-Tag); k3s `.27` nur noch Legacy/manell |
| Härtung | dasselbe Skript (`app/hardening/harden-standalone.cli`) | dasselbe Skript + WAR-Bake per Embedded-Server (`deploy-war.cli`, Scanner bleibt aus) |
| Tests | — | JUnit 5 (`TaxNumberValidatorTest`, 12 Fälle) — Build wird bei Rot rot, bevor ein Image entsteht |
| Zweck | schnelle lokale Offline-Builds, Upstream-Vergleich | das, was im Cluster läuft (= Demo): ein Push, null Handgriffe bis Staging |

Satz dazu: *„WildFly ist der Upstream, aus dem Red Hat EAP baut — ich fahre beide, damit ich Unterschiede sehe. Im Cluster läuft überall dasselbe EAP-Artefakt: Staging folgt dem `ci`-Tag automatisch, Prod nur nach Freigabe per gepinntem Digest-Tag."*

## 1. Vorbereitung 15 Minuten vor Gesprächsbeginn (07:45 Uhr)

Keine Tunnel mehr nötig — `kubectl` spricht direkt mit allen drei Clustern
(Kubeconfigs unter `~/.kube/config.d/`, 6443 in den Host-Firewalls offen):

```nu
# Gesundheit aller Cluster (je <5s erwartet)
kubectl --kubeconfig ~/.kube/config.d/microshift-dell.yaml get nodes
kubectl --kubeconfig ~/.kube/config.d/microshift-lenovo.yaml get nodes
kubectl --kubeconfig ~/.kube/config.d/k3s-staging.yaml get nodes
# Flux-Sync (beide müssen True zeigen)
nix run nixpkgs#fluxcd -- get kustomizations --kubeconfig ~/.kube/config.d/microshift-dell.yaml
```

Vier Browser-Tabs in genau dieser Reihenfolge:

1. **Tab 1 (Architektur & Konzepte):** `README.md` + `docs/betriebskonzept.md`.
2. **Tab 2 (CI/CD-Kette):** GitHub Actions (grüner `build-eap.yml`-Lauf) + Quay-Tags (`lfst/steuer-pruefdienst`) + `flux get kustomizations`.
3. **Tab 3 (Live-Endpunkte):** Port-Forwards bereitlegen —
   `kubectl port-forward svc/steuer-pruefdienst 18080:8080` (Dell) bzw. `:18081` (Lenovo) — dann `http://localhost:18080/api/info`.
4. **Tab 4 (Monitoring):** `ops/monitoring/alerts.yml` + live `/health/ready` über denselben Port-Forward auf 9990.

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

### Minute 2:15 - 3:30 | Tab 2+3: CI/CD live (Anforderungen 1, 2, 6)

- **Zeigen:** Mini-Change (z. B. `version` in `TaxValidationResource`), `git push` — dann der Reihe nach:
  1. Actions-Lauf live (Build → `Tests run: 12` → Push `sha-*` + `ci` nach Quay),
  2. `flux get kustomizations` (Staging synct automatisch),
  3. neue Pods + `curl /api/info` mit neuem Wert.
- **Sagen:**
  - *„Ein Push, null Handgriffe bis Staging: Build, zwölf Unit-Tests, Härtungs-Check, Push mit immutable Tags, Flux-Rollout mit Health-Gates."*
  - *„Prod folgt nicht automatisch, sondern nur nach Freigabe — ich pinne den getesteten `sha`-Tag, committe, Flux synct. Selber Digest überall."*
  - *„Die Test-Stufe ist ehrlich: Domain-Logik unit-getestet, Endpoint-Verhalten via Deployment-Verifikation. Reine Container-Tests ohne echten Server wären der nächste Ausbau."*

### Minute 3:30 - 5:00 | Tab 4: Monitoring (Anforderungen 3, 5, 6)

- **Zeigen:** `alerts.yml` + Dashboard-JSON (beide versioniert) + live `curl` auf `/health/ready` und `/metrics` (Management-Port 9990, antworten beide).
- **Sagen:**
  - *„Die Verträge stehen: `/health/ready` für den Betrieb, `/metrics` für die Überwachung — beide live abfragbar. Drei Alarmregeln und ein Grafana-Dashboard liegen versioniert im Repo."*
  - *„Ehrlich dazu: Ein Prometheus, der das scraped, läuft hier noch nicht — die Endpunkte und Regeln sind fertig, der Scraper ist der nächste Ausbau. Genau so würde ich es auch produktiv staffeln: erst instrumentieren, dann einsammeln."*

## 4. Rückfallplan (kein Screen-Sharing)

> *„Kein Problem, in drei Sätzen: Ein Steuer-Fachverfahren als EAP-Container — Build, zwölf Unit-Tests und Härtung laufen in GitHub Actions, das Image landet mit immutable Tags in meiner eigenen Quay-Registry, Flux rollt Staging automatisch aus und Prod nur nach Freigabe. Non-Root mit OpenShift-SCC, dasselbe Artefakt überall, daneben eine WildFly-OSS-Variante für den Upstream-Vergleich."*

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
- **„Flux-Controller unter anyuid?"**
  - *„Nein — bewusst nicht. Auf MicroShift 4.22 wird eine `anyuid`-Bindung für diese Controller still ignoriert (kein Fehler, keine Wirkung, verifiziert). Alle sechs laufen unter `nonroot-v2` per RoleBinding — passt exakt zu ihrer Spec und ist das kleinere Privileg."*
- **„WAR zur Build-Zeit statt Scanner?"**
  - *„Der Scanner bleibt aus (Angriffsfläche). Die WAR wird per Embedded-Server deployt und landet in `standalone.xml` — immutable Artifact. Gelernt: kein `emptyDir` auf `standalone/data` legen, das verdeckt das Content-Repo und der Boot stirbt."*
- **„Refactoring hat das Deployment gekillt?"**
  - *„Ja — `protected`-Konstruktor, RESTEasy erzeugt die Resource selbst und braucht `public`. Die Pipeline hat es gefangen: Tests grün, aber Boot-Fehler im Cluster. Fix ein Wort, Lehre: Domain-Logik testen reicht nicht, der Boot gehört zur Verifikation."*
