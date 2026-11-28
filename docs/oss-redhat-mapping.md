# OSS ↔ Red Hat: Mapping für unser Homelab

Stand: 28.11.2026. Wozu: Interview-Antwort auf „Open Source oder Red Hat —
wo ist der Unterschied, und was fahrt ihr wo?" Secrets: keine enthalten.

| Open Source | Red-Hat-Analog | Was läuft WO (fett = Realität) | Kernunterschied |
|---|---|---|---|
| k3s (Rancher/CNCF) | MicroShift (RH-Build von OCP) | **Staging: k3s**; **Prod Lenovo: MicroShift** | RH: Support, SCC-Härtung per Default, Lifecycle-Matrix; k3s: ein Binary, minimal, Community |
| WildFly | JBoss EAP 8.0 | **beide Cluster: JBoss EAP 8** (Image `eap8`); WildFly nirgends deployed | gleiche Codebasis; EAP: getestete Patch-Stände, CVE-SLAs, langer Lifecycle |
| Debian 13 | RHEL 9.9 | **N150/Dell/VMs: Debian**; **Lenovo: RHEL** | RHEL: Zertifizierungen (FIPS/CC), Insights/Lightspeed, 10 Jahre Support |
| OpenJDK (Temurin/Debian) | UBI 9 + OpenJDK (RH-Build) | **App-Image: UBI 9 + OpenJDK**; Temurin nirgends | UBI frei nutzbar und RH-getestet; Support an Subskription gebunden |
| containerd (pur) | CRI-O im RH-Stack | **Staging: containerd** (k3s-Default); **Lenovo: CRI-O** (MicroShift) | Technik vergleichbar; RH: getestete Kombination + Support |
| Flux (CNCF) | OpenShift GitOps (Argo CD) | **geplant: Flux auf Staging**; Argo CD nirgends | Flux: leicht, CLI/Git-nativ; RH: Support + Konsolen-Integration |
| Podman (pur) | Podman via RHEL-Subskription | **Runner + Lenovo: Podman** (Pakete aus RHEL-Repos) | gleiches Tool; RH: signierte Pakete, getestet, Support |
| Proxmox VE | OpenShift Virtualization (KubeVirt) | **N150 + Dell: Proxmox**; OCP-Virt nirgends | Proxmox: klassisch KVM+LXC; OCP-Virt: VMs als Kubernetes-Objekte im RH-Stack |
| GitHub Actions (self-hosted) | OpenShift Pipelines (Tekton) | **Runner `.28`: GitHub Actions**; Tekton nirgends (bewusste Alternative) | GH: externer Runner-Dienst; Tekton: läuft als Workload im Cluster |
| Docker Hub / GHCR | registry.redhat.io + Quay + RH-Maven | **genutzt: registry.redhat.io** (Base-Images, EAP-Packs, per Service-Account); Docker Hub nirgends | RH-Quellen: signiert, CVE-gepflegt, per CDN; im Build per Service-Account gezogen |
| Ansible (CLI) | Ansible Automation Platform | **Inventar + Dell-Bringup per Ansible-CLI**; AAP nirgends | AAP: Tower/Controller, Automation Hub, Rollen-Support; CLI: Handbetrieb |

Leitsatz fürs Gespräch: *Gleiches Artefakt überall (ein Image für Staging
und Prod), Red-Hat-Stack dort, wo Support/Zertifizierung zählen (OS,
Plattform, App-Server), OSS dort, wo leicht und ersetzbar gewinnt
(k3s-Staging, Flux, Proxmox).*
