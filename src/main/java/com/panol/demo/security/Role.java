package com.panol.demo.security;

public enum Role {
    OPERATOR,
    VIEWER;

    public String asAuthority() {
        return "ROLE_" + this.name();
    }
}