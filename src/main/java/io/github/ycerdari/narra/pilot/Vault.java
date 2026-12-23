package io.github.ycerdari.narra.pilot;

import javax.crypto.Cipher;
import javax.crypto.spec.*;
import java.nio.ByteBuffer;
import java.security.*;
import java.util.*;
import static java.nio.charset.StandardCharsets.UTF_8;

final class Vault {
    static byte[] transform(boolean seal,String context,byte[] data){
        String key=System.getenv("NARRA_FILE_KEY");
        if(key==null) throw new IllegalStateException("Configure NARRA_FILE_KEY before accessing protected files.");
        try {
            byte[] raw=Base64.getDecoder().decode(key);
            if(raw.length!=32) throw new GeneralSecurityException();
            byte[] iv=new byte[12];
            if(seal) new SecureRandom().nextBytes(iv);
            else System.arraycopy(data,0,iv,0,12);
            Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(seal?Cipher.ENCRYPT_MODE:Cipher.DECRYPT_MODE,new SecretKeySpec(raw,"AES"),new GCMParameterSpec(128,iv));
            cipher.updateAAD(context.getBytes(UTF_8));
            if(!seal) return cipher.doFinal(data,12,data.length-12);
            byte[] body=cipher.doFinal(data);
            return ByteBuffer.allocate(body.length+12).put(iv).put(body).array();
        } catch(GeneralSecurityException|IllegalArgumentException ex){
            throw new IllegalStateException("Cannot access protected data. Check the original file key.");
        }
    }
}
