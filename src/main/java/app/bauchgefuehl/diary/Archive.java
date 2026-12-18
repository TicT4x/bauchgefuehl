package app.bauchgefuehl.diary;

import java.io.*;
import java.nio.ByteBuffer;
import java.security.SecureRandom;
import java.util.Arrays;
import javax.crypto.*;
import javax.crypto.spec.*;

/** BG01: random salt followed by one journal and one record per referenced photo.
 * Each file has an independent derived key. Record number determines the GCM nonce.
 * The authenticated journal specifies the number and order of all remaining records.
 */
final class Archive {
    private static final int MAGIC=0x42473031, LIMIT=16*1024*1024;
    private final SecretKeySpec key;
    private long index;
    private Archive(char[] password,byte[] salt)throws Exception{
        PBEKeySpec spec=new PBEKeySpec(password,salt,600000,256);
        try{
            byte[] bytes=SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
            key=new SecretKeySpec(bytes,"AES");
            Arrays.fill(bytes,(byte)0);
        }finally{spec.clearPassword();}
    }
    static Archive create(DataOutputStream out,char[] password)throws Exception{
        byte[] salt=new byte[32];
        new SecureRandom().nextBytes(salt);
        out.writeInt(MAGIC);
        out.write(salt);
        return new Archive(password,salt);
    }
    static Archive open(DataInputStream in,char[] password)throws Exception{
        if(in.readInt()!=MAGIC)throw new IOException();
        byte[] salt=new byte[32];
        in.readFully(salt);
        return new Archive(password,salt);
    }
    private Cipher cipher(int mode)throws Exception{
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
        byte[] nonce=ByteBuffer.allocate(12).putInt(MAGIC).putLong(index++).array();
        c.init(mode,key,new GCMParameterSpec(128,nonce));
        return c;
    }
    void write(DataOutputStream out,byte[] plain)throws Exception{
        if(plain.length==0||plain.length>LIMIT)throw new IOException();
        byte[] data=cipher(Cipher.ENCRYPT_MODE).doFinal(plain);
        out.writeInt(data.length);
        out.write(data);
    }
    byte[] read(DataInputStream in)throws Exception{
        int size=in.readInt();
        if(size<=16||size>LIMIT+16)throw new IOException();
        byte[] data=new byte[size];
        in.readFully(data);
        return cipher(Cipher.DECRYPT_MODE).doFinal(data);
    }
    void finish(DataInputStream in)throws Exception{
        if(in.read()!=-1)throw new IOException();
    }
}
