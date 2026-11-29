package com.carrental.shared.pagination;

import com.carrental.shared.error.DomainException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.DateTimeException;
import java.time.Instant;
import java.util.Base64;
import java.util.regex.Pattern;

/**
 * Mã hoá vị trí trang thành chuỗi Base64 URL-safe có phiên bản và dấu phạm vi.
 * Dấu phạm vi phát hiện cursor dùng nhầm giữa hai tài khoản hoặc hàng chờ. Use case luôn kiểm quyền.
 */
public final class TimeCursorCodec {
    private static final byte VERSION = 1;
    private static final int HASH_BYTES = 32;
    private static final int HEADER_BYTES = 1 + HASH_BYTES + Long.BYTES + Integer.BYTES;
    private final String namespace;
    private final Pattern codeFormat;

    /**
     * @param namespace định danh ổn định của một danh sách
     * @param codeFormat biểu thức chính quy của mã nghiệp vụ trong danh sách
     */
    public TimeCursorCodec(String namespace, String codeFormat) {
        this.namespace = namespace;
        this.codeFormat = Pattern.compile(codeFormat);
    }

    /**
     * @param position khoá thời gian và mã nghiệp vụ của dòng cuối đã trả
     * @param actor mã tài khoản đã được use case xác thực
     * @return cursor có thể gửi trong query string, giữ chính xác micro giây
     */
    public String encode(TimePagePosition position, String actor) {
        if (!codeFormat.matcher(position.code()).matches()) throw new IllegalArgumentException("Invalid cursor code.");
        byte[] code = position.code().getBytes(StandardCharsets.US_ASCII);
        byte[] content = ByteBuffer.allocate(HEADER_BYTES + code.length)
                .put(VERSION).put(scope(actor)).putLong(position.time().getEpochSecond())
                .putInt(position.time().getNano()).put(code).array();
        return Base64.getUrlEncoder().withoutPadding().encodeToString(content);
    }

    /**
     * @param token cursor từ request, hoặc {@code null} để bắt đầu từ trang đầu
     * @param actor mã tài khoản đang đọc danh sách
     * @return khoá mà trang sau phải đọc tiếp sau đó, hoặc {@code null} cho trang đầu
     * @throws DomainException nếu cursor sai định dạng, phiên bản, phạm vi hoặc vị trí
     */
    public TimePagePosition decode(String token, String actor) {
        if (token == null) return null;
        try {
            if (!token.matches("[A-Za-z0-9_-]{1,104}")) throw new IllegalArgumentException();
            var raw = Base64.getUrlDecoder().decode(token);
            if (raw.length <= HEADER_BYTES || raw.length > HEADER_BYTES + 32
                    || !Base64.getUrlEncoder().withoutPadding().encodeToString(raw).equals(token)) {
                throw new IllegalArgumentException();
            }
            var data = ByteBuffer.wrap(raw);
            if (data.get() != VERSION) throw new IllegalArgumentException();
            byte[] hash = new byte[HASH_BYTES];
            data.get(hash);
            if (!MessageDigest.isEqual(hash, scope(actor))) throw new IllegalArgumentException();
            long seconds = data.getLong();
            int nanos = data.getInt();
            if (nanos < 0 || nanos >= 1_000_000_000) throw new IllegalArgumentException();
            byte[] tail = new byte[data.remaining()];
            data.get(tail);
            var code = new String(tail, StandardCharsets.US_ASCII);
            if (!codeFormat.matcher(code).matches()) throw new IllegalArgumentException();
            return new TimePagePosition(Instant.ofEpochSecond(seconds, nanos), code);
        } catch (IllegalArgumentException | DateTimeException failure) {
            throw DomainException.invalidInput("cursor is invalid for this queue or account.");
        }
    }

    /** Gắn phạm vi mà không đặt mã tài khoản dạng rõ trong cursor. */
    private byte[] scope(String actor) {
        try {
            return MessageDigest.getInstance("SHA-256").digest((namespace + "\n" + actor).getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException failure) {
            throw new IllegalStateException("SHA-256 is required for cursors.", failure);
        }
    }
}
