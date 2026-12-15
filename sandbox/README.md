# Sandbox-Deployment (Red Hat Developer Sandbox)

Live-Stand vom 15.12.2026, Namespace `dima-kirichenko-dev`.
Homelab stillgelegt -> Demo laeuft in der kostenlosen Developer Sandbox
(OpenShift auf AWS, 30-Tage-Trial, Pods werden nach 12 Stunden geloescht).

## Reihenfolge

```bash
# 1. API-Key-Secret anlegen (Wert nie committen, siehe secret.example.yaml)
oc create secret generic steuer-pruefdienst-api \
  --from-literal=api-key="$(openssl rand -base64 24)"

# 2. Anwendung: BuildConfig baut aus GitHub (app/Containerfile.eap8),
#    Deployment 2 Replicas + PDB + HPA, Service, Route, NetworkPolicy
oc apply -f sandbox/01-app.yaml

# 3. Monitoring: Prometheus (scrapt :9990/metrics) + Grafana mit Dashboard
oc apply -f sandbox/02-monitoring.yaml
```

Hinweise:
- Flux/GitOps ist in der Sandbox nicht moeglich (kein Cluster-Admin);
  Auto-Rollout laeuft ueber ImageStream-Trigger am Deployment.
- EAP liefert /metrics mit leerem Content-Type, deshalb
  `fallback_scrape_protocol: PrometheusText0.0.4` in der Prometheus-Konfig.
- Echte EAP-Metriknamen: `base_memory_*`, `jboss_undertow_*`.
- Alles in einem Namespace (Sandbox-Grenze); zu Hause/RZ App und
  Monitoring in getrennten Namespaces.
