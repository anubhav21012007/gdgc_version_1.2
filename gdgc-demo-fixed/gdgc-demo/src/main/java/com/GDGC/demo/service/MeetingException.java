package com.GDGC.demo.service;

/** A rule was broken. status = HTTP status the controller should answer with. */
public class MeetingException extends RuntimeException {
    private final int status;

    public MeetingException(int status, String message) {
        super(message);
        this.status = status;
    }

    public int getStatus() { return status; }
}
