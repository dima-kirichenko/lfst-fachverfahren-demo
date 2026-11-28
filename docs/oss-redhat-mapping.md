# OSS ↔ Red Hat: Mapping für unser Homelab

Stand: 28.11.2026. Wozu: Interview-Antwort auf „Open Source oder Red Hat —
wo ist der Unterschied, und was fahrt ihr wo?" Secrets: keine enthalten.

| Open Source | Red-Hat-Analog | Einsatzort bei uns | Kernunterschied |
|---|---|---|---|
| k3s (Rancher/CNCF) | MicroShift (RH-Build von OCP) | k3s: Staging `.27`; MicroShift: Prod Lenovo | RH: Support, SCC-Härtung per Default, Lifecycle-Matrix; k3s: ein Binary, minimal, Community |
| WildFly | JBoss EAP 8.0 | beide Cluster (Image `eap8`) | gleiche Codebasis; EAP: getestete Patch-Stände, CVE-SLAs, langer Lifecycle |
| Debian 13 | RHEL 9.9 | Debian: N150/Dell/VMs; RHEL: Lenovo | RHEL: Zertifizierungen (FIPS/CC), Insights/Lightspeed, 10 Jahre Support |
| OpenJDK (Temurin/Debian) | UBI 9 + OpenJDK (RH-Build) | App-Image-Basis überall | UBI frei nutzbar und RH-getestet; Support an Subskription gebunden |
| CRI-O / containerd (pur) | CRI-O im RH-Stack | unter k3s und MicroShift | Technik fast gleich; RH: getestete Kombination + Support |
| Flux (CNCF) | OpenShift GitOps (Argo CD) | geplant: Flux auf Staging | Flux: leicht, CLI/Git-nativ; RH: Support + Konsolen-Integration |
| Podman (pur) | Podman via RHEL-Subskription | Runner, Lenovo (Image-Handling) | gleiches Tool; RH: signierte Pakete, getestet, Support |
| Proxmox VE | OpenShift Virtualization (KubeVirt) | N150 + Dell (Hypervisoren) | Proxmox: klassisch KVM+LXC; OCP-Virt: VMs als Kubernetes-Objekte im RH-Stack |
| GitHub Actions (self-hosted) | OpenShift Pipelines (Tekton) | Runner `.28` baut Images | GH: externer Runner-Dienst; Tekton: läuft als Workload im Cluster |
| Docker Hub / GHCR | registry.redhat.io + Quay + RH-Maven | Base-Images, EAP-Feature-Packs | RH-Quellen: signiert, CVE-gepflegt, per CDN; im Build per Service-Account gezogen |
| Ansible (CLI) | Ansible Automation Platform | Inventar liegt vor (`infra/ansible`) | AAP: Tower/Controller, Automation Hub, Rollen-Support; CLI: Handbetrieb |

Leitsatz fürs Gespräch: *Gleiches Artefakt überall (ein Image für Staging
und Prod), Red-Hat-Stack dort, wo Support/Zertifizierung zählen (OS,
Plattform, App-Server), OSS dort, wo leicht und ersetzbar gewinnt
(k3s-Staging, Flux, Proxmox).*
