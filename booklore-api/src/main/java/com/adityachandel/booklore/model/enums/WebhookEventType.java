package com.adityachandel.booklore.model.enums;

import lombok.Getter;

@Getter
public enum WebhookEventType {
    BOOK_ADDED("book.added", "Triggered when a new book is added to the library"),
    BOOK_UPDATED("book.updated", "Triggered when book metadata is updated"),
    BOOK_DELETED("book.deleted", "Triggered when a book is deleted from the library");

    private final String eventName;
    private final String description;

    WebhookEventType(String eventName, String description) {
        this.eventName = eventName;
        this.description = description;
    }
}
