# Status Homelab + Demo — Stand 29.11.2026 morgens

Lebendige Datei: bei jedem Meilenstein aktualisieren. Details in
`docs/lenovo-e470-rhel-bringup.md` und `docs/oss-redhat-mapping.md`.

## Erreicht (DONE)

- [x] N150: Proxmox-Stack grün (Staging `.27`, Runner `.28`, Backup So 02:00)
- [x] Dell E5470 (`.29`): Proxmox 9.3.1, gehärtet, Lid-Ignore, Firewall
- [x] FritzBox: Reservierungen `.26`–`.31` (Doppel-`.29` behoben)
- [x] PXE-Pipeline auf Laptop (dnsmasq + Fileserver + Firewall-Regeln)
- [x] Lenovo (`.31`): RHEL 9.9, registriert, Insights aktiv, Portal grün
- [x] Lenovo: VG `rhel` mit ~38 GB frei, Lid-Ignore (Headless ok)
- [x] MicroShift 4.22.20 `Ready`, Pull-Secret, Firewall, `nonroot-v2`-SCC
- [x] Demo-App auf k3s UND MicroShift deployed, `/api/info` tariffYear 2026
- [x] Runtime-Label korrigiert (EAP 8.0), Image-Update beide Cluster verifiziert
- [x] Repo-Backport: EAP-Pfade, eigene SA, SCC-RoleBinding (committet)
- [x] Doku gepusht, Secret-Checks bestanden, Developer-Sub (gratis) geklärt
- [x] Dell-VM 246 (`microshift-dell`, `.37`): RHEL 9.9, MicroShift 4.22 Ready, App deployed+verifiziert
- [x] Demo per SSH-Tunnel im Browser vergleichbar (8080 staging / 8081 prod / 8082 dell) — ABGELOEST: Route + Port-Forward, Tunnel aus dem Leitfaden gestrichen
- [x] Flux-Bootstrap Dell-Staging + Prod-Lenovo (je 6 Controller unter nonroot-v2), App-Sync beidseitig Ready
- [x] WAR-Bake ins Image (Embedded-Server-Deploy, Scanner aus) — kein Hand-Deploy mehr
- [x] `environment` pro Umgebung (APP_ENV staging vs. production-rechenzentrum, per Overlay-Config)
- [x] Dell apt: Enterprise-Repo deaktiviert (Backup unter /root), no-subscription grün
- [x] Quay-VM 247 (`lfst-quay`, `.30`): Quay v3.12.5 per Quadlet, API 200, rebootfest
- [x] CI-Push grün: build-eap.yml pusht sha-* + ci nach Quay (Secrets LFST_REGISTRY_* gesetzt)
- [x] Flux auf Dell-Staging: Bootstrap grün, alle 6 Controller unter nonroot-v2, App-Sync `steuer-pruefdienst` Ready
- [x] Flux auf Lenovo-Prod: Bootstrap beim 1. Versuch grün (Binding vorab angelegt), alle 6 Controller Running, Prod-Promotion per gepinntem sha-Tag, beide Pods WAR OK + `/api/info` verifiziert
- [x] RESTEASY003190 geheilt: public No-Args-Konstruktor (JAX-RS erzeugt Resource selbst) — Dell + Prod laufen mit refactortem Code, `/api/validate` live verifiziert
- [x] Prod-Route mit eigenem Hostnamen (`steuer-pruefdienst-prod...`, Staging/Prod-URLs trennbar)
- [x] Config-Wahrheit: Staging meldet `environment: staging` (Overlay-Patch auf ConfigMap), Prod `production-rechenzentrum` — Umgebung per Config, nicht per Artefakt
- [x] WAR-Bake ins Image (Embedded-Server-Deploy zur Build-Zeit, Scanner aus): frische Pods antworten ohne Hand-Deploy (`/api/info` tariffYear 2026, EAP 8.0) — eap-data-Volume entfernt (verdeckte Content-Repo), imagePullPolicy Always für beweglichen ci-Tag
- [x] Unit-Tests (JUnit 5, 12 Fälle, 0 Fehler): TaxNumberValidator extrahiert, `skipTests` raus — Build wird bei Rot rot, bevor ein Image entsteht

## Offen (TODO)

- [ ] Secrets-Management klaeren (Sealed/External, sobald nötig — aktuell: Cluster-Secrets ausserhalb von Git, Robot-Token per Quay-UI rotierbar)
- [ ] Image-Automation verdrahten (Controller installiert, `ci`-Rollover derzeit per `rollout restart`)
- [ ] Dell als 2. k3s-Node (nach Interview) — STATTDESSEN GETAN: MicroShift-VM 246 als Prod-Parität (geplant war k3s-Node, MicroShift gibt echte Vergleichbarkeit)
- [ ] OCI/ARM-Status klaeren (Stretch-Goal)

## Naechste Schritte (So 29.11. Prep-Tag / Mo 30.11. 08:00 Interview)

1. Flux-Bootstrap + Sync-Verifikation
2. Demo-Dry-Run (beide APIs, Validate-Beispiele, Tunnel-Start auswendig)
3. Prüfer-Runde: PXE-Kette, Stage2-Ordner, RHEL9-Entscheidung, SCC, Tunnel-vs-Ingress
