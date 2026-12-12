package org.donttreadonmysmartphone.app;

import android.content.Context;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.AtomicFile;
import java.io.*;
import java.math.BigInteger;
import java.security.*;
import java.security.cert.Certificate;
import java.security.cert.CertificateFactory;
import java.security.spec.PKCS8EncodedKeySpec;
import java.util.Date;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;
import org.bouncycastle.asn1.x500.X500Name;
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder;
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;

/** ADB identity encrypted at rest using the Android Keystore; never exported or logged. */
final class LocalAdbIdentity {
    private static final String ALIAS = "dtoms_local_adb_aes_v1";
    final PrivateKey key;
    final Certificate certificate;
    private LocalAdbIdentity(PrivateKey key, Certificate certificate) {
        this.key = key; this.certificate = certificate;
    }
    private static SecretKey wrappingKey(boolean create) throws Exception {
        KeyStore store = KeyStore.getInstance("AndroidKeyStore");
        store.load(null);
        Key existing = store.getKey(ALIAS, null);
        if (existing instanceof SecretKey) return (SecretKey) existing;
        if (!create) throw new IOException("Identidade ADB não pode ser decifrada.");
        KeyGenerator gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        gen.init(new KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256).build());
        return gen.generateKey();
    }
    static LocalAdbIdentity load(Context context) throws Exception {
        AtomicFile file = new AtomicFile(new File(context.getNoBackupFilesDir(), "local-adb.identity"));
        if (file.getBaseFile().exists() || new File(file.getBaseFile().getPath()+".bak").exists()) {
            byte[] stored = file.readFully();
            if (stored.length < 29 || stored.length > 65536 || stored[0] != 1) throw new IOException("Identidade ADB inválida.");
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, wrappingKey(false), new GCMParameterSpec(128, stored, 1, 12));
            byte[] clear = cipher.doFinal(stored, 13, stored.length-13);
            try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(clear))) {
                byte[] pk = readPart(in); byte[] cert = readPart(in);
                if (in.read() != -1) throw new IOException("Identidade ADB inválida.");
                try {
                    return new LocalAdbIdentity(KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(pk)),
                        CertificateFactory.getInstance("X.509").generateCertificate(new ByteArrayInputStream(cert)));
                } finally { java.util.Arrays.fill(pk,(byte)0); }
            } finally { java.util.Arrays.fill(clear,(byte)0); }
        }
        SecureRandom random = new SecureRandom();
        KeyPairGenerator gen = KeyPairGenerator.getInstance("RSA");
        gen.initialize(2048, random);
        KeyPair kp = gen.generateKeyPair();
        long now = System.currentTimeMillis();
        X500Name name = new X500Name("CN=Dont-Tread-On-My-Smartphone");
        Certificate cert = new JcaX509CertificateConverter().getCertificate(
            new JcaX509v3CertificateBuilder(name, new BigInteger(128,random).add(BigInteger.ONE),
                new Date(now-86400000L), new Date(now+315360000000L), name, kp.getPublic())
                .build(new JcaContentSignerBuilder("SHA256withRSA").build(kp.getPrivate())));
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        byte[] pk = kp.getPrivate().getEncoded();
        try (DataOutputStream out = new DataOutputStream(buffer)) {
            byte[] der = cert.getEncoded();
            out.writeInt(pk.length); out.write(pk); out.writeInt(der.length); out.write(der);
        } finally { java.util.Arrays.fill(pk,(byte)0); }
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, wrappingKey(true));
        byte[] clear = buffer.toByteArray();
        byte[] encrypted;
        try { encrypted = cipher.doFinal(clear); }
        finally { java.util.Arrays.fill(clear,(byte)0); }
        byte[] iv = cipher.getIV();
        if (iv.length != 12) throw new IOException("IV inesperado.");
        FileOutputStream out = file.startWrite();
        try { out.write(1); out.write(iv); out.write(encrypted); file.finishWrite(out); }
        catch (Exception e) { file.failWrite(out); throw e; }
        return new LocalAdbIdentity(kp.getPrivate(),cert);
    }
    private static byte[] readPart(DataInputStream in) throws IOException {
        int size = in.readInt();
        if (size <= 0 || size > 32768 || size > in.available()) throw new IOException("Identidade inválida.");
        byte[] bytes = new byte[size]; in.readFully(bytes); return bytes;
    }
}
