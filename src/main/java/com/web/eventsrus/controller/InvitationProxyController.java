package com.web.eventsrus.controller;

import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.net.URI;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClient;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.multipart.MultipartHttpServletRequest;

/**
 * The invitation pages call /invitation-api/** in the browser; this relays it to the backend's public
 * /api/v1/invitations/** (no login on either side). Only that one backend path prefix is reachable, so the
 * browser never gets a way to call any other backend endpoint through here.
 */
@RestController
public class InvitationProxyController {

    private static final String PREFIX = "/invitation-api";
    private static final String TARGET = "/api/v1/invitations";

    private final RestClient backend;
    private final String baseUrl;

    public InvitationProxyController(RestClient backendRestClient,
            @Value("${eventsrus.backend.base-url}") String baseUrl) {
        this.backend = backendRestClient;
        this.baseUrl = baseUrl.replaceAll("/+$", "");
    }

    @RequestMapping(PREFIX + "/**")
    public ResponseEntity<byte[]> relay(HttpServletRequest req) throws IOException {
        String rest = req.getRequestURI().substring(PREFIX.length());
        if (rest.contains("..") || rest.contains("//")) {
            return ResponseEntity.badRequest().build();
        }
        String query = req.getQueryString();
        URI uri = URI.create(baseUrl + TARGET + rest + (query == null ? "" : "?" + query));

        RestClient.RequestBodySpec spec = backend.method(HttpMethod.valueOf(req.getMethod())).uri(uri);
        // Cloudflare tells us the visitor's country; pass it on for the admin funnel report.
        String country = req.getHeader("CF-IPCountry");
        if (country != null && country.matches("[A-Za-z]{2}")) {
            spec = spec.header("X-Visitor-Country", country);
        }
        if (req instanceof MultipartHttpServletRequest multipart) {
            // Spring already consumed the raw stream while parsing the upload, so rebuild the multipart body.
            MultiValueMap<String, Object> parts = new LinkedMultiValueMap<>();
            multipart.getParameterMap().forEach((k, values) -> {
                for (String v : values) {
                    parts.add(k, v);
                }
            });
            for (var entry : multipart.getMultiFileMap().entrySet()) {
                for (MultipartFile f : entry.getValue()) {
                    HttpHeaders partHeaders = new HttpHeaders();
                    if (f.getContentType() != null) {
                        partHeaders.setContentType(MediaType.parseMediaType(f.getContentType()));
                    }
                    String filename = f.getOriginalFilename();
                    parts.add(entry.getKey(), new HttpEntity<>(new ByteArrayResource(f.getBytes()) {
                        @Override
                        public String getFilename() {
                            return filename;
                        }
                    }, partHeaders));
                }
            }
            spec = spec.contentType(MediaType.MULTIPART_FORM_DATA);
            spec.body(parts);
        } else if (req.getContentLength() > 0) {
            spec = spec.contentType(MediaType.parseMediaType(
                    req.getContentType() == null ? MediaType.APPLICATION_JSON_VALUE : req.getContentType()));
            spec.body(req.getInputStream().readAllBytes());
        }

        return spec.exchange((request, response) -> {
            byte[] body = response.getBody().readAllBytes();
            ResponseEntity.BodyBuilder out = ResponseEntity.status(response.getStatusCode());
            MediaType type = response.getHeaders().getContentType();
            if (type != null) {
                out.contentType(type);
            }
            return out.body(body);
        });
    }
}
