# Wiederherstellung des Demo-Setups (Runbook)

**Zweck:** Wenn Laptop, VMs oder Registry verloren sind: dieses Setup Schritt für
Schritt wieder aufbauen. Stand: 11.12.2026. Keine Secrets in diesem Dokument --
alles Geheime (Tokens, Passwoerter) wird neu erzeugt oder aus Quay/GitHub/VM
geholt, nie hier eingetragen.

**Was in Git lebt (ueberlebt alles):** App-Code + Tests, Containerfiles,
Haertungsskripte, k8s-Basis, apps/staging+prod, clusters/staging+prod (Flux),
CI-Workflow, Doku.
**Was NICHT in Git lebt (muss neu gebaut werden):** VMs, Registry-Inhalte,
Cluster-Secrets (Pull-Secrets), GitHub-Secrets, Kubeconfigs, RHSM-Registrierung.

## 0. Ziel-Topologie

| Host / VM | IP | Rolle |
|---|---|---|
| pve-n150 (Proxmox) | .26 | Hypervisor 1 |
| VM 244 lfst-staging (k3s) | .27 | Legacy, nicht mehr Staging |
| VM 245 lfst-runner | .28 | GitHub-Actions-Runner (CI) |
| pve-dell (Proxmox) | .29 | Hypervisor 2 |
| VM 247 lfst-quay | .30 | Quay-Registry (privat) |
| Lenovo E470 (RHEL 9.9) | .31 | Prod-Cluster (MicroShift) |
| VM 246 microshift-dell | .37 | Staging-Cluster (MicroShift) |
| Template VM 9000 | - | debian13-cloud (nur auf pve-n150) |

FritzBox: Reservierungen fuer .26-.31, .37 (MACs dokumentieren, siehe Bringup-Logs).

## 1. Proxmox-Hosts

1. Hosts mit Proxmox VE 9.x (Debian 13 basis) betreiben, `vmbr0` mit statischer IP
   (.26 bzw. .29), Enterprise-Repo deaktivieren (Backup der .sources-Datei), 
   `pve-no-subscription` aktiv -- sonst `apt-get update` Exit 100.
2. Template auf `pve-n150`: VM 9000 `debian13-cloud` (2 Cores, 2048 MB, 8G auf
   local-lvm, cloud-init-faehig, User `debian`, SSH-Key hinterlegt).
   Achtung: Template existiert NUR auf pve-n150, nicht auf pve-dell.
   Cloud-Init-Disk muss auf `local-lvm` liegen (`qm set <id> --ide2 local-lvm:cloudinit`),
   `local` als content-type `vm-vol` bootet nicht.

## 2. Quay-VM (247) -- der groesste manuelle Teil

1. `qm clone 9000 247 --name lfst-quay --full 1`, dann `qm set 247 --memory 4096`,
   `qm resize 247 scsi0 +32G` (-> 40G), cloud-init: IP .30/24, GW+DNS .1,
   Hostname `lfst-quay`. Starten, SSH als `debian`.
2. In der VM: `apt-get install -y podman` (Podman 5.x, kein Docker).
3. Images: `postgres:15`, `redis:7`, `quay.io/projectquay/quay:v3.12.5`
   (Tag `release-3.12` existiert NICHT -- nur `v3.12.x`-Tags).
4. Quadlet (rootful) in `/etc/containers/systemd/`:
   - `quay-net.network`
   - `quay-postgres.container` (Volume quay-postgres, POSTGRES_USER/DB=quay,
     EnvironmentFile=/root/quay-secrets/postgres.env)
   - `quay-redis.container` (Volume quay-redis)
   - `quay.container` (Image v3.12.5, PublishPort 8080:8080,
     Volume quay-config:/conf/stack, Volume quay-storage:/datastorage)
5. Secrets: `openssl rand -hex` fuer DB-PW, SECRET_KEY, Admin-PW ->
   `/root/quay-secrets/` (chmod 600). Nie ausgeben.
6. `config.yaml` (minimal): SERVER_HOSTNAME=192.168.178.30:8080,
   PREFERRED_URL_SCHEME=http, DB_URI auf quay-postgres, REDIS_HOSTNAME,
   AUTHENTICATION_TYPE=Database, SUPER_USERS=[quayadmin],
   FEATURE_USER_INITIALIZE=true, FEATURE_SECURITY_SCANNER=false (kein Clair).
7. Bekannte Stolpersteine (alle schon getroffen):
   - config.yaml + storage `chown 1001:1001` (Image laeuft als User 1001),
     chmod 600 behalten.
   - DB braucht `CREATE EXTENSION IF NOT EXISTS pg_trgm;` (sonst Boot-Fehler).
   - systemd 257 verweigert `enable` generierter Quadlet-Units ->
     Wrapper-Service `/etc/systemd/system/quay-stack.service` (oneshot,
     `Wants=` alle Units, `WantedBy=multi-user.target`), `enable --now`.
8. Verifikation: `curl http://192.168.178.30:8080/api/v1/discovery` -> 200.
9. Erster Admin: im Browser `quayadmin` anlegen (Passwort nur der Mensch).
   Ohne Mailserver wird nichts verifiziert -> in DB direkt:
   `UPDATE "user" SET verified = true WHERE username = 'quayadmin';`
   (Tabelle heisst `"user"`, Spalte `verified`.)
10. Org `lfst` anlegen -- Quay verlangt eine ANDERE E-Mail als der User-Account
    (z. B. `name+lfst@domain`). Repo `lfst/steuer-pruefdienst` (privat).
    Robot: Namensfeld nur `ci` eintragen -> wird `lfst+ci`; Write-Recht aufs Repo.
    Token kopieren (nur in GitHub-Secrets und Cluster-Pull-Secrets, nie in Git/Chat).

## 3. GitHub-Secrets (Repo Settings -> Secrets -> Actions)

| Name | Wert |
|---|---|
| `LFST_REGISTRY_URL` | `192.168.178.30:8080` |
| `LFST_REGISTRY_USERNAME` | `lfst+ci` |
| `LFST_REGISTRY_PASSWORD` | Robot-Token (Quay-UI) |
| `REGISTRY_USERNAME` | Red-Hat-Registry-Service-Account |
| `REGISTRY_PASSWORD` | dessen Token |

Token rotieren: Quay-UI -> Robot -> Regenerate Token -> GitHub-Secret +
Cluster-Pull-Secrets + `/tmp/quay-token`-Bereinigung (History!) erneuern.

## 4. CI-Runner (VM 245)

GitHub-Actions-Runner installieren, Labels `self-hosted, linux, proxmox-staging`
(muss zu `runs-on` in `.github/workflows/build-eap.yml` passen). Tools: podman,
git, curl. Registry insecure: `.30:8080` in
`/etc/containers/registries.conf.d/99-lfst.conf` (sonst kein HTTP-Push).

## 5. MicroShift-Nodes (Lenovo physisch, Dell-VM 246)

1. RHEL 9.9 per PXE-Kickstart (Details: `docs/lenovo-e470-rhel-bringup.md` /
   `dell-e5470-bringup.md`), RHSM registrieren, Insights aktivieren.
2. MicroShift 4.22 installieren (Tarball/RPM), Pull-Secret
   `/etc/crio/openshift-pull-secret` (Red-Hat-Portal), Node starten.
3. Registry insecure fuer Quay:
   `/etc/containers/registries.conf.d/99-lfst-quay.conf` (prefix/location
   `192.168.178.30:8080`, insecure = true), dann `systemctl restart crio`.
4. Firewall: `6443/tcp` oeffnen (`firewall-cmd --permanent --add-port=6443/tcp`
   + reload) -- sonst "no route to host" vom Laptop.
5. Kubeconfig: NICHT `/var/lib/microshift/resources/kubeadmin/kubeconfig`
   (Server=localhost), sondern `.../kubeadmin/<hostname>`. Falls TLS-Fehler
   "certificate signed by unknown authority": CA aus
   `/var/lib/microshift/certs/ca-bundle/service-account-token-ca.crt` in die
   Kubeconfig patchen (`certificate-authority-data`).
6. Laptop: Kubeconfigs nach `~/.kube/config.d/` (chmod 600).

## 6. Flux-Bootstrap (pro Cluster)

1. **Abkuerzung (vor dem Bootstrap):** Namespace `flux-system`, 6 ServiceAccounts
   (helm-, kustomize-, notification-, source-, image-reflector-,
   image-automation-controller) und RoleBinding auf
   ClusterRole `system:openshift:scc:nonroot-v2` anlegen.
   Befund: Auf MicroShift 4.22 ignorieren diese Controller `anyuid`-Bindungen
   still (kein Fehler, keine Pods) -- `nonroot-v2` passt zur Spec.
2. Bootstrap (Kubeconfig passend setzen, GITHUB_TOKEN = `gh auth token`):
   `flux bootstrap github --owner=dima-kirichenko --repository=lfst-fachverfahren-demo --branch=main --path=clusters/staging --personal --components-extra=image-reflector-controller,image-automation-controller`
   (fuer Prod `--path=clusters/prod`.)
   Bootstrap committet selbst -> vor lokalem Push `git pull --rebase`.
3. Pull-Secret pro Cluster (Token nur aus Datei, nie tippen):
   `kubectl create secret docker-registry quay-lfst -n fachverfahren-steuer --docker-server=192.168.178.30:8080 --docker-username='lfst+ci' --docker-password=<token> --dry-run=client -o yaml | save -f /tmp/qs.yaml`
   dann `kubectl apply -f /tmp/qs.yaml` und Datei loeschen.

## 7. Laptop-Seite (NixOS)

- `/etc/hosts` ist read-only: Eintraege ueber `networking.extraHosts` in
  `configuration.nix` + `nixos-rebuild switch`.
- Fuer GerAete ohne hosts-Datei (Handy): `nip.io`-Zweit-Routen (in
  `apps/*/route-phone.yaml`), z. B. `steuer-pruefdienst.192-168-178-37.nip.io`.

## 8. Verifikation (Definition of Done)

- `flux get kustomizations` -> beide `True` (pro Cluster).
- `kubectl get pods -n fachverfahren-steuer` -> 2/2 Running.
- `https://steuer-pruefdienst-fachverfahren-steuer.apps.example.com/api/info`
  -> `"environment":"staging"`; Prod-URL -> `"production-rezentrum"` (siehe Route).
- `/api/validate?steuernummer=91234567890` -> `validFormat: true`, mit `123` -> false.
- `gh run list --workflow build-eap.yml` -> gruen, `Tests run: 12`.

## 9. Bekannte Fallen (aus der Aufbau-Historie)

1. `ci`-Tag aendert sich nie im Namen -> `imagePullPolicy: Always`, sonst cached Kubelet alte Images.
2. `emptyDir` auf `standalone/data` verdeckt das Deployment-Content-Repo -> Boot-Fehler.
3. JAX-RS-Resource braucht `public` No-Args-Konstruktor (RESTEASY003190).
4. `podman push --all-tags` existiert nicht -> zwei Einzel-Pushes.
5. Prod-Promotion = `newTag` auf `sha-*` setzen + Push; Staging folgt `ci`.
6. Staging-Rollout nach `ci`-Push braucht `rollout restart` (Tag-Name unveraendert).

## 10. Werkzeuge pinnen (optional)

Auf NixOS gilt: Nix-DevShell statt mise -- `flake.nix` mit DevShell
(kubectl, fluxcd, gh, git, openssl, dig) + `direnv`/`nix-direnv` aktiviert
dieselben Tools automatisch, ohne FHS-Binaries. mise funktioniert fuer
statische Go/Rust-CLIs, bricht bei dynamisch gelinkten Prebuilds (node, ruby).
`just` oder Nushell-Skripte sind fuer Einzelaufgaben die schlichtere Wahl.
