package io.github.ycerdari.narra.pilot;

import javax.crypto.Cipher;
import javax.crypto.spec.*;
import java.nio.ByteBuffer;
import java.security.*;
import java.util.*;
import static java.nio.charset.StandardCharsets.UTF_8;

final class Vault {
    private static String desktopKey;
    private static synchronized String key(){
        String supplied=System.getenv("NARRA_FILE_KEY");
        if(supplied!=null)return supplied;
        if(desktopKey!=null)return desktopKey;
        if(!System.getProperty("os.name").startsWith("Windows"))throw new IllegalStateException("Configure the file key.");
        try{
            var ps=java.nio.file.Path.of(System.getenv("SystemRoot"),"System32","WindowsPowerShell","v1.0","powershell.exe");
            var process=new ProcessBuilder(ps.toString(),"-NoProfile","-NonInteractive","-Command",
                "$ErrorActionPreference='Stop'; Add-Type -AssemblyName System.Security; "+
                "$path=Join-Path $env:LOCALAPPDATA 'Narra/pilot.key'; "+
                "[Convert]::ToBase64String([Security.Cryptography.ProtectedData]::Unprotect([IO.File]::ReadAllBytes($path),$null,'CurrentUser'))")
                .redirectError(ProcessBuilder.Redirect.DISCARD).start();
            if(!process.waitFor(15,java.util.concurrent.TimeUnit.SECONDS)){process.destroyForcibly();throw new java.io.IOException();}
            String value=new String(process.getInputStream().readAllBytes(),UTF_8).strip();
            if(process.exitValue()!=0||Base64.getDecoder().decode(value).length!=32)throw new java.io.IOException();
            return desktopKey=value;
        }catch(InterruptedException ex){Thread.currentThread().interrupt();throw new IllegalStateException("File key access interrupted.");}
        catch(Exception ex){throw new IllegalStateException("Use the original Windows sign-in and pilot.key. Complete pilot setup first.");}
    }
    static byte[] transform(boolean seal,String context,byte[] data){
        String key=key();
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
