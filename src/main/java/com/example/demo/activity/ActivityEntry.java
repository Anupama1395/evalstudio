package com.example.demo.activity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "activity_entry")
public class ActivityEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 30)
    private String kind;

    @Column(nullable = false, length = 500)
    private String message;

    @Column(length = 200)
    private String link;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    protected ActivityEntry() {
    }

    public ActivityEntry(String kind, String message, String link) {
        this.kind = kind;
        this.message = message.length() > 500 ? message.substring(0, 500) : message;
        this.link = link;
        this.createdAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public String getKind() { return kind; }
    public String getMessage() { return message; }
    public String getLink() { return link; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
