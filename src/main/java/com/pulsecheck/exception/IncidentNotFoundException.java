package com.pulsecheck.exception;

public class IncidentNotFoundException extends ResourceNotFoundException{
    public IncidentNotFoundException(Object id) {
        super("Incident", id);
    }
}
