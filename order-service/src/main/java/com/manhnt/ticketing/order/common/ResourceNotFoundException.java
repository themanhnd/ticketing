// common/ResourceNotFoundException.java
package com.manhnt.ticketing.order.common;

public class ResourceNotFoundException extends RuntimeException {
    public ResourceNotFoundException(String message) {
        super(message);
    }
}