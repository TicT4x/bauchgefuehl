package app.bauchgefuehl.diary;

import java.io.*;
import java.util.Arrays;

public class ArchiveTest {
    static final char[] password="Beispiel für einen Test".toCharArray();
    static final byte[] journal="{\"rows\":[{}]}".getBytes();
    static final byte[] photo=new byte[2000000];
    static byte[] backup()throws Exception{
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        DataOutputStream out=new DataOutputStream(bytes);
        Archive a=Archive.create(out,password);
        a.write(out,journal);
        a.write(out,photo);
        return bytes.toByteArray();
    }
    static void restore(byte[] data,char[] pass)throws Exception{
        DataInputStream in=new DataInputStream(new ByteArrayInputStream(data));
        Archive a=Archive.open(in,pass);
        if(!Arrays.equals(a.read(in),journal)||!Arrays.equals(a.read(in),photo))throw new AssertionError();
        a.finish(in);
    }
    static void reject(byte[] data,char[] pass)throws Exception{
        try{restore(data,pass);throw new AssertionError();}
        catch(IOException|javax.crypto.AEADBadTagException expected){}
    }
    public static void main(String[] args)throws Exception{
        new java.util.Random(1).nextBytes(photo);
        byte[] data=backup();
        restore(data,password);
        if(Arrays.equals(data,backup()))throw new AssertionError();
        reject(data,"falsch".toCharArray());
        reject(Arrays.copyOf(data,data.length-1),password);
        reject(Arrays.copyOf(data,data.length+1),password);
        data[data.length-10]^=1;
        reject(data,password);
        System.out.println("Archive tests passed");
    }
}
