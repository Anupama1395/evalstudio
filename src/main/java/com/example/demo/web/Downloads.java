package com.example.demo.web;

import java.nio.charset.StandardCharsets;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

/** Builds "save as" file responses; removes duplicated header code from two controllers. */
final class Downloads {

    private Downloads() {
    }

    static ResponseEntity<byte[]> attachment(String fileName, String contentType, byte[] body) {
        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION,
                ContentDisposition.attachment().filename(fileName, StandardCharsets.UTF_8).build().toString())
            .contentType(MediaType.parseMediaType(contentType + ";charset=UTF-8"))
            .body(body);
    }
}
