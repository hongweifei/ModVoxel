package dev.modvoxel.network.client;

import java.io.IOException;

/**
 * 当服务端明确拒绝登录时，由 {@link NetworkClient#connect} 抛出。
 */
public final class LoginRejectedException extends IOException {

    private static final long serialVersionUID = 1L;

    private final String reason;

    public LoginRejectedException(String reason) {
        super("Login rejected: " + reason);
        this.reason = reason;
    }

    public String reason() {
        return reason;
    }
}
