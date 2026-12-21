package dev.modvoxel.network.server;

import dev.modvoxel.network.protocol.Protocol;

import java.io.IOException;
import java.util.Locale;

/**
 * 用于登录、持久性和占位符的共享用户名规范化和验证规则。
 */
final class PlayerNames {

    private PlayerNames() {
    }

    static String normalize(String username) {
        return username.toLowerCase(Locale.ROOT);
    }

    /** 登录规则：1..16 个可打印的非空白、非控制字符。 */
    static boolean isValid(String username) {
        if (username == null) {
            return false;
        }
        int length = username.length();
        if (length < 1 || length > Protocol.MAX_USERNAME_LENGTH) {
            return false;
        }
        for (int index = 0; index < length; ) {
            int codePoint = username.codePointAt(index);
            if (Character.isWhitespace(codePoint) || Character.isSpaceChar(codePoint)
                    || Character.isISOControl(codePoint)) {
                return false;
            }
            index += Character.charCount(codePoint);
        }
        return true;
    }

    /** 持久性规则：相同的登录规则，报告为检查 IO 失败。 */
    static void validateSaved(String username) throws IOException {
        if (!isValid(username)) {
            throw new IOException("Invalid saved username '" + username + "'");
        }
    }
}
