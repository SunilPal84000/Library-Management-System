package com.library.security;

import org.springframework.security.core.GrantedAuthority;

import java.util.Collection;

public class SecurityUser extends org.springframework.security.core.userdetails.User {

    private final long tokenVersion;

    public SecurityUser(String username,
                        String password,
                        boolean enabled,
                        long tokenVersion,
                        Collection<? extends GrantedAuthority> authorities) {
        super(username, password, enabled, true, true, true, authorities);
        this.tokenVersion = tokenVersion;
    }

    public long getTokenVersion() {
        return tokenVersion;
    }
}
