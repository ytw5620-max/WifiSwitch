package com.wifiswitch;
import android.content.Context;
import android.security.keystore.*;
import android.util.Base64;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;
import java.security.KeyStore;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

final class Secrets {
    private static final String ALIAS="wifi_password_v2";
    private static SecretKey key() throws Exception {
        KeyStore ks=KeyStore.getInstance("AndroidKeyStore"); ks.load(null);
        if(!ks.containsAlias(ALIAS)){
            KeyGenerator g=KeyGenerator.getInstance("AES","AndroidKeyStore");
            g.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());
            g.generateKey();
        }
        return (SecretKey)ks.getKey(ALIAS,null);
    }
    static String encode(String password) throws Exception {
        if(password.isEmpty())return "";
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.ENCRYPT_MODE,key());
        byte[] iv=c.getIV(), data=c.doFinal(password.getBytes(StandardCharsets.UTF_8));
        byte[] all=new byte[iv.length+data.length]; System.arraycopy(iv,0,all,0,iv.length); System.arraycopy(data,0,all,iv.length,data.length);
        return Base64.encodeToString(all,Base64.NO_WRAP);
    }
    static String decode(String val) throws Exception {
        if(val.isEmpty())return "";
        byte[] raw=Base64.decode(val,Base64.NO_WRAP);
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.DECRYPT_MODE,key(),new GCMParameterSpec(128,Arrays.copyOf(raw,12)));
        return new String(c.doFinal(Arrays.copyOfRange(raw,12,raw.length)),StandardCharsets.UTF_8);
    }
}
