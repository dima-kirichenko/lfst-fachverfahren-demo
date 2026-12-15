# lfst-fachverfahren-demo: Referenzarchitektur für den Betrieb von Steuer-Fachanwendungen

Dieses Repository demonstriert den automatisierten, gehärteten und überwachten Betrieb einer behördlichen Jakarta-EE-Fachanwendung (`steuer-pruefdienst`) auf **Red Hat JBoss EAP 8** (per Galleon-Feature-Packs auf UBI 9 provisioniert, kein WildFly mehr im laufenden System).

Es verbindet eine lokale Virtualisierungsumgebung (**Proxmox VE**: GMKtec NucBox G3 Plus mit Self-Hosted CI/CD-Runner + privater Quay-Registry, Dell Latitude E5470 als MicroShift-Staging-Host) mit einem entkoppelten Zielknoten (**Lenovo ThinkPad E470**: RHEL 9.9 + MicroShift 4.22 als OpenShift-kompatible Produktions-Demo). Oracle Cloud ARM bleibt Stretch-Goal.

> **Aktueller Stand (15.12.2026): Live-Deployment in der Red Hat Developer Sandbox.**
> Das Homelab ist derzeit stillgelegt, deshalb läuft die Demo aktuell in der kostenlosen
> Red Hat Developer Sandbox (OpenShift auf AWS, 30-Tage-Trial, Namespace `dima-kirichenko-dev`):
>
> - **Build:** OpenShift BuildConfig aus diesem GitHub-Repo (`app/Containerfile.eap8`, nur öffentliche
>   Red-Hat-Registries), Image in die interne Sandbox-Registry, Auto-Rollout per ImageStream-Trigger
>   (Flux ist in der Sandbox nicht möglich — kein Cluster-Admin; GitOps läuft zu Hause auf MicroShift).
> - **Workload:** 2 Replicas mit PodDisruptionBudget, Topology-Spread und HPA (2–5, CPU 70 %),
>   Zero-Trust-NetworkPolicy (App-Port nur Router/eigener Namespace, Management-Port 9990 nur Monitoring),
>   Health-Probes auf `:9990/health/ready|live`, Route mit Edge-TLS.
> - **Anwendungssicherheit:** `/api/validate` verlangt einen API-Key (`X-API-Key`-Header, Wert aus
>   Kubernetes Secret via Umgebungsvariable, nie im Code/Repo — siehe `ApiKeyFilter.java`);
>   ohne Key HTTP 401, `/api/info` bleibt öffentlich.
> - **Monitoring:** Prometheus + Grafana im selben Namespace, Scrape von `:9990/metrics`
>   (EAP liefert leeren Content-Type → `fallback_scrape_protocol: PrometheusText0.0.4` nötig;
>   echte Metriknamen sind `base_memory_*` / `jboss_undertow_*`), drei Alert-Regeln aus
>   `ops/monitoring/alerts.yml`, Dashboard aus `ops/monitoring/grafana-dashboard-fachverfahren.json`.
> - **Sandbox-Grenzen:** Pods werden nach 12 Stunden gelöscht, Trial endet nach 30 Tagen,
>   kein eigener Cluster (Namespace auf geteiltem Cluster), keine Persistenz/Datenbank in der Demo.

---

## 1. Architekturübersicht

```text
+-------------------------------------------------------------------------+
| Homelab (Proxmox VE 9.3.1)                                              |
|                                                                         |
|  N150 (GMKtec NucBox G3 Plus, Intel N150)                               |
|  +-------------------------------+                                      |
|  | VM 245: Self-Hosted Runner    |                                      |
|  | - GitHub Actions (Build+Test) |                                      |
|  +-------------------------------+                                      |
|  | VM 247: lfst-quay             |                                      |
|  | - Quay v3.12.5, privates Repo |                                      |
|  |   lfst/steuer-pruefdienst     |                                      |
|  +-------------------------------+                                      |
|  | VM 244: lfst-staging (k3s,    |                                      |
|  | Legacy, kein Staging mehr)    |                                      |
|  +-------------------------------+                                      |
|                                                                         |
|  Dell E5470 (pve-dell, i5-6300U)                                        |
|  +-------------------------------+                                      |
|  | VM 246: microshift-dell       |                                      |
|  | - RHEL 9.9 + MicroShift 4.22  |                                      |
|  | - STAGING (Flux folgt ci)     |                                      |
|  +-------------------------------+                                      |
+----------------------------------+--------------------------------------+
                                   |
   CI (Runner): Build + 12 Tests + Haertung + WAR-Bake -> Push
                                   | sha-*/ci nach Quay; Flux synct beide
                                   v
+-------------------------------------------------------------------------+
| Prod (Lenovo ThinkPad E470 - RHEL 9.9 + MicroShift 4.22)                |
| - Flux-gepinnt (sha-*), eigene Route, APP_ENV=production-rechenzentrum |
|  +-------------------------------------------------------------------+  |
|  | Namespace: fachverfahren-steuer (gilt staging- wie prod-seitig,|  |
|  | gleiches Artefakt, Umgebung per Config-Overlay)                 |  |
|  |  [Pod: steuer-pruefdienst (JBoss EAP 8.0 / Jakarta EE 10)]      |  |
|  |  - Non-Root (UID 10001, dedicated SA, nonroot-v2)              |  |
|  |  - Beschreibbares Root nötig (EAP schreibt History)            |  |
|  |  - JBoss CLI Haertung + WAR-Bake (Scanner aus)                 |  |
|  |  - Readiness & Liveness Probes (/health/ready, /health/live)   |  |
|  +----------------------------------+------------------------------+  |
|                                     | Route (eigener Hostname je Env)  |
|  +---------------------------------v---------------------------------+  |
|  | Monitoring (Repo-vorbereitet: Prometheus + Grafana, Rollout offen)|  |
|  +-------------------------------------------------------------------+  |
+-------------------------------------------------------------------------+
| Offen: Oracle Cloud ARM (Stretch-Goal), Secrets-Management (Sealed/    |
| External), Image-Automation (Controller installiert, Rollover manuell)  |
+-------------------------------------------------------------------------+
```

---

## 2. Abdeckung der Anforderungen im Fachverfahrensbetrieb

| Anforderung aus dem Aufgabengebiet | Technische Umsetzung in diesem Repository |
|---|---|
| **1. Bereitstellung von Fachanwendungen auf Basis von Linux-Systemen** | Reproduzierbare Bereitstellung des Jakarta-EE-Fachverfahrens `steuer-pruefdienst` auf gehärtetem Linux mittels Build-Pipeline (`.github/workflows/build-eap.yml`, Runner) plus Push immutable Tags (`sha-*` + `ci`) nach Quay und GitOps-Rollout mit Health-Gates auf beide Cluster (Flux: Staging folgt `ci`, Prod per `sha`-Pin mit Freigabe; `.github/workflows/deploy-fachverfahren.yml` ist Legacy und manuell deaktiviert). |
| **2. Konfiguration und Einrichtung von VM-Umgebungen und Containerumgebungen** | Deklarative VM-Bereitstellung für Proxmox mittels OpenTofu (`infra/tofu/main.tf`) sowie MicroShift 4.22 auf RHEL 9.9 (Lenovo Prod + Dell-VM Staging, beide Kickstart PXE-Netinstall). k3s auf VM 244 nur noch Legacy. |
| **3. Monitoring und Überwachung der Betriebsbereitschaft der Applikationsserver** | MicroProfile-Health-Checks (`ReadinessHealthCheck.java`, live auf `/health/ready` + Metriken auf `/metrics`), Alarmregeln (`ops/monitoring/alerts.yml`) und Grafana-Dashboard (`ops/monitoring/grafana-dashboard-fachverfahren.json`). Seit 15.12.2026 live in der Red Hat Developer Sandbox ausgerollt: Prometheus scrapt `:9990/metrics` (Target UP), Grafana-Dashboard provisioniert. |
| **4. Implementierung von Anwendungssicherheit auf Containerbasis, JBoss und EAP** | Automatisierte Härtung von JBoss EAP 8 per JBoss-CLI (`app/hardening/harden-standalone.cli`, u. a. Deployment-Scanner aus), Non-Root-Container mit dedizierter ServiceAccount (UID 10001, SCC `nonroot-v2` auf MicroShift), Entzug aller Linux-Capabilities (`k8s/deployment.yaml`, `k8s/rbac.yaml`) und strikte Netzwerksegmentierung (`k8s/networkpolicy.yaml`). Hinweis: Root-Dateisystem bewusst beschreibbar — EAP persistiert `standalone_xml_history` (leeres History-Volume als Kompromiss). |
| **5. Erstellung von Konzepten zum Betrieb von Fachverfahren im Rechenzentrum** | Vollständiges Betriebskonzept in `docs/betriebskonzept.md` (SLA, Wartungsfenster, Rollback, Wiederanlauf) und Sicherheitskonzept in `docs/sicherheitskonzept.md`. |
| **6. Mitarbeit in abteilungsübergreifenden Arbeitsgruppen** | Verbindliche Schnittstellenverträge (Health-Probes, Metriken, externe Konfiguration über ConfigMaps/Secrets) zwischen Anwendungsentwicklung, Systembetrieb und Informationssicherheit (siehe `docs/betriebskonzept.md`, Abschnitt 6). |
| **7. Virtuelle Maschinen (Proxmox / Hypervisor)** | Proxmox-VM-Automation für Staging und Self-Hosted Runner inklusive Snapshot-Konzept vor produktiven Freigaben (`infra/tofu/main.tf`). |
| **8. Containertechnologie auf Basis von OpenShift / Kubernetes** | Basis-Manifeste in `k8s/` plus Umgebungs-Overlays in `apps/` (`staging` folgt `ci`, `prod` pinnt `sha-*`) laufen auf MicroShift 4.22 (Dell-VM Staging, Lenovo Prod; SCC `nonroot-v2`, UID 10001 fest). k3s nur noch Legacy. |

---

## 3. Verzeichnisstruktur

- `app/` - Jakarta-EE-10-Fachanwendung (`steuer-pruefdienst`), JBoss-CLI-Härtungsskript und OpenShift-kompatibles `Containerfile`
- `infra/tofu/` - OpenTofu-Definitionen für den Oracle Cloud ARM Rechenzentrumsknoten und die Proxmox-Staging-VM
- `infra/ansible/` - Ansible-Playbooks und Rollen zur Linux-Basishärtung und Laufzeitkonfiguration
- `k8s/` - Kubernetes-Basis-Manifeste (Namespace, ConfigMap, ServiceAccount, SCC-RoleBinding, Deployment, Service, Route, NetworkPolicy) — umgebungsneutral, wird per Overlay spezialisiert
- `apps/staging/` + `apps/prod/` - Kustomize-Overlays pro Umgebung: Staging folgt dem beweglichen `ci`-Tag (`imagePullPolicy: Always`, eigene `APP_ENV`), Prod pinnt freigegebene `sha-*`-Tags und setzt den eigenen Routen-Hostnamen — Promotion = eine Zeile + Push
- `clusters/staging/` + `clusters/prod/` - Flux-GitOps-Anker je Cluster (`flux-system` + App-Kustomization, per `flux bootstrap` verwaltet)
- `.github/workflows/build-eap.yml` - CI: Build + 12 Unit-Tests + Härtung + WAR-Bake, Push immutable Tags nach Quay
- `docs/` - Betriebskonzept, Sicherheitskonzept, Interview-Leitfaden, Lenovo-Bringup, OSS↔Red-Hat-Mapping, Statusboard
- `ops/monitoring/` - Prometheus-Konfiguration, Alert-Regeln und Grafana-Dashboard für die Betriebsbereitschaft
- `ops/scripts/` - Skript zur automatisierten Prüfung der Betriebsbereitschaft (`verify-readiness.sh`)

---

## 4. Schnellstart (Kommandos für Nushell)

### Ein-Befehl-Trockenlauf (Kompletter Stack: Gehärteter WildFly + Prometheus + Grafana)

Mit dem Startskript wird die Jakarta-EE-Anwendung gebaut, der gehärtete WildFly-Container (`UID 10001:0`, `read_only: true`, `cap_drop: ALL`) zusammen mit Prometheus und einem voll vorprovisionierten Grafana-Dashboard gestartet und anschließend automatisch durch `verify-readiness.sh` auf Betriebsbereitschaft geprüft:

```nu
cd /home/dima/Documents/lfst-fachverfahren-demo

# 0. Einmalig: Admin-Passwort fuer Grafana in .env hinterlegen (nie committen)
cp .env.example .env
# GF_SECURITY_ADMIN_PASSWORD in .env setzen, z.B. mit: openssl rand -base64 24

# 1. Gesamten Demo-Stack bauen, starten und automatisch verifizieren
bash ops/scripts/demo-up.sh

# 2. Live-Konfigurationswechsel im Gespräch simulieren (Veranlagungsjahr 2027, Version 1.1.0)
bash ops/scripts/demo-live-update.sh 2027 1.1.0

# 3. Nach dem Gespräch Stack wieder sauber beenden
bash ops/scripts/demo-down.sh
```

### Manueller Build mit offiziellem Red Hat JBoss EAP 8 Image (über Red Hat Developer Subscription RH00798)

Mit deiner aktiven Red Hat Developer Subscription (`SKU: RH00798`, Account `11925553`, bis zu 16 RHEL-Nodes) kannst du das Fachverfahren direkt auf dem offiziellen **Red Hat JBoss EAP 8.0 (RHEL 9)** Image aus `registry.redhat.io` bauen:

```nu
cd /home/dima/Documents/lfst-fachverfahren-demo/app

# 1.Anmeldung an der Red Hat Container Registry
podman login registry.redhat.io

# 2. Offizielles JBoss-EAP-8-Image auf RHEL-9-Basis mit JBoss-CLI-Härtung bauen
podman build -t localhost/lfst-steuer-pruefdienst-eap8:1.0.0 -f Containerfile.eap8 .
```

### Manueller Build und Einzel-Container-Test (WildFly 31 Upstream / Rootless Podman)

```nu
# 1. In das Anwendungsverzeichnis wechseln und WAR-Artefakt bauen
cd app
mvn clean package -DskipTests

# 2. Gehärtetes WildFly-Container-Image (OSS-Variante) mit Podman erstellen
podman build -t localhost/lfst-steuer-pruefdienst:oss -f Containerfile .

# 3. Container im Rootless-Modus mit schreibgeschütztem Root-Dateisystem starten
podman run --rm -d --name steuer-pruefdienst -p 8080:8080 -p 9990:9990 --read-only --tmpfs /opt/jboss/wildfly/standalone/tmp:rw,noexec,nosuid,size=64m --tmpfs /opt/jboss/wildfly/standalone/log:rw,noexec,nosuid,size=64m --tmpfs /opt/jboss/wildfly/standalone/data:rw,noexec,nosuid,size=64m localhost/lfst-steuer-pruefdienst:oss

# 4. Betriebsbereitschaft und Fachverfahren-Endpunkt prüfen
http get http://127.0.0.1:8080/api/info
http get http://127.0.0.1:9990/health/ready
```

### Bereitstellung im Kubernetes-Cluster (k3s / OpenShift-kompatibel)

```nu
# 1. Namespace, Konfiguration, ServiceAccount und Workload anwenden
kubectl apply -f k8s/namespace.yaml
kubectl apply -f k8s/configmap.yaml
kubectl apply -f k8s/serviceaccount.yaml
kubectl apply -f k8s/rbac.yaml
kubectl apply -f k8s/deployment.yaml
kubectl apply -f k8s/service.yaml
# ACHTUNG: k8s/networkpolicy.yaml NICHT blind anwenden (erwartet Namespaces
# ingress-system/monitoring, blockt sonst Route-Traffic auf MicroShift).
# k8s/openshift-route.yaml braucht echte Domain statt Platzhalter.

# 2. Rollout-Status überwachen
kubectl rollout status deployment/steuer-pruefdienst -n fachverfahren-steuer --timeout=60s

# 3. Automatisierte Prüfung der Betriebsbereitschaft ausführen
bash ops/scripts/verify-readiness.sh http://127.0.0.1:8080 http://127.0.0.1:9990
```

---

## 5. Weiterführende Dokumentation

- **Betriebskonzept:** `docs/betriebskonzept.md`
- **Sicherheitskonzept (Linux, Container, WildFly/JBoss EAP):** `docs/sicherheitskonzept.md`
- **5-Minuten Live-Demo Leitfaden:** `docs/interview-demo-leitfaden.md`
