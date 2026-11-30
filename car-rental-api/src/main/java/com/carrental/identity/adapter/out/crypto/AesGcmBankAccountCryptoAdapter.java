package com.carrental.identity.adapter.out.crypto;

import com.carrental.identity.application.port.out.BankAccountCryptoPort;
import com.carrental.identity.config.BankAccountCryptoKey;
import com.carrental.identity.domain.BankAccount;
import com.carrental.identity.domain.ProtectedBankAccount;
import org.springframework.stereotype.Component;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import java.nio.charset.StandardCharsets;
import java.nio.ByteBuffer;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

/** BR-214: mã hoá cả ngân hàng/số/tên trong một phong bì, mỗi lần ghi nonce 96-bit mới. */
@Component
class AesGcmBankAccountCryptoAdapter implements BankAccountCryptoPort {
    private final BankAccountCryptoKey key;
    private final SecureRandom random = new SecureRandom();
    AesGcmBankAccountCryptoAdapter(BankAccountCryptoKey key) { this.key = key; }

    @Override public ProtectedBankAccount protect(BankAccount bankAccount, String owner) {
        byte[] plaintext = encode(bankAccount);
        try {
            byte[] nonce = new byte[12]; random.nextBytes(nonce);
            var cipher = cipher(Cipher.ENCRYPT_MODE, nonce, owner);
            return new ProtectedBankAccount(key.version(), Base64.getEncoder().encodeToString(nonce),
                    Base64.getEncoder().encodeToString(cipher.doFinal(plaintext)));
        } catch (GeneralSecurityException | RuntimeException failure) { throw safeFailure(failure); }
        finally { Arrays.fill(plaintext, (byte) 0); }
    }

    @Override public BankAccount reveal(ProtectedBankAccount bankAccount, String owner) {
        byte[] plaintext = null;
        try {
            if (bankAccount.keyVersion() != key.version()) throw new GeneralSecurityException();
            byte[] nonce = Base64.getDecoder().decode(bankAccount.nonceBase64());
            if (nonce.length != 12) throw new GeneralSecurityException();
            plaintext = cipher(Cipher.DECRYPT_MODE, nonce, owner)
                    .doFinal(Base64.getDecoder().decode(bankAccount.ciphertextBase64()));
            var buffer = ByteBuffer.wrap(plaintext);
            var result = new BankAccount(read(buffer), read(buffer), read(buffer));
            if (buffer.hasRemaining()) throw new GeneralSecurityException();
            return result;
        } catch (GeneralSecurityException | RuntimeException failure) { throw safeFailure(failure); }
        finally { if (plaintext != null) Arrays.fill(plaintext, (byte) 0); }
    }

    /** AAD có namespace/phiên bản/chủ; copy bản mã giữa hai khách không giải mã được. */
    private Cipher cipher(int mode, byte[] nonce, String owner) throws GeneralSecurityException {
        if (owner == null || !owner.matches("TK-[A-Z0-9]{6}")) throw new GeneralSecurityException();
        var cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(mode, key.key(), new GCMParameterSpec(128, nonce));
        cipher.updateAAD(("car-rental/bank-account/v1\n" + key.version() + "\n" + owner).getBytes(StandardCharsets.UTF_8));
        return cipher;
    }

    /** Ba chuỗi UTF-8 có độ dài riêng, không phụ thuộc dấu phân cách trong tên/tài khoản. */
    private static byte[] encode(BankAccount account) {
        byte[][] fields = {account.bankCode().getBytes(StandardCharsets.UTF_8),
                account.accountNumber().getBytes(StandardCharsets.UTF_8), account.accountHolder().getBytes(StandardCharsets.UTF_8)};
        try {
            var buffer = ByteBuffer.allocate(12 + Arrays.stream(fields).mapToInt(field -> field.length).sum());
            for (byte[] field : fields) buffer.putInt(field.length).put(field);
            return buffer.array();
        } finally { for (byte[] field : fields) Arrays.fill(field, (byte) 0); }
    }
    private static String read(ByteBuffer buffer) {
        int size = buffer.getInt();
        if (size < 1 || size > buffer.remaining()) throw new IllegalArgumentException();
        var field = buffer.slice(); field.limit(size); buffer.position(buffer.position() + size);
        return StandardCharsets.UTF_8.decode(field).toString();
    }
    private static IllegalStateException safeFailure(Exception original) {
        var safe = new IllegalStateException("Bank account cryptographic operation failed.");
        safe.setStackTrace(original.getStackTrace()); return safe;
    }
}
