package com.courseai.module.course.controller;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.InputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

@RestController
public class ImageProxyController {

    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    @GetMapping("/image-proxy")
    public void proxy(@RequestParam String url, HttpServletResponse response) {
        try {
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .header("Referer", "https://www.bilibili.com")
                    .header("User-Agent", "Mozilla/5.0")
                    .timeout(Duration.ofSeconds(10))
                    .GET().build();

            HttpResponse<InputStream> resp = HTTP.send(req, HttpResponse.BodyHandlers.ofInputStream());

            String contentType = resp.headers().firstValue("Content-Type").orElse("image/jpeg");
            response.setContentType(contentType);
            response.setHeader("Cache-Control", "public, max-age=86400");

            byte[] buf = new byte[8192];
            int n;
            try (InputStream in = resp.body()) {
                while ((n = in.read(buf)) != -1) {
                    response.getOutputStream().write(buf, 0, n);
                }
            }
        } catch (Exception e) {
            response.setStatus(404);
        }
    }
}
