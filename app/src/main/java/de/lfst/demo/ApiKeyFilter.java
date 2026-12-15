package de.lfst.demo;

import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerRequestFilter;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.Provider;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * API-Key-Schutz fuer den fachlichen Endpunkt.
 * Der Schluessel kommt aus der Umgebung (Kubernetes Secret), nie aus dem Code.
 * Ist kein API_KEY gesetzt (lokale Entwicklung), bleibt der Endpunkt offen.
 * /api/info bleibt bewusst oeffentlich (Status-/Versionsauskunft).
 */
@Provider
public class ApiKeyFilter implements ContainerRequestFilter {

    @Override
    public void filter(ContainerRequestContext requestContext) {
        String path = requestContext.getUriInfo().getPath();
        if (!path.endsWith("validate")) {
            return;
        }
        String expected = System.getenv("API_KEY");
        if (expected == null || expected.isBlank()) {
            return;
        }
        String provided = requestContext.getHeaderString("X-API-Key");
        boolean ok = provided != null && MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                provided.getBytes(StandardCharsets.UTF_8));
        if (!ok) {
            requestContext.abortWith(Response.status(Response.Status.UNAUTHORIZED)
                    .type(MediaType.APPLICATION_JSON)
                    .entity("{\"error\":\"unauthorized\",\"message\":\"X-API-Key header required\"}")
                    .build());
        }
    }
}
