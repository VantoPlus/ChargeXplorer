// Copyright (c) 2026 VantoPlus
// SPDX-License-Identifier: MIT
package io.github.vantoplus.chargexplorer;

import java.io.*;
import java.net.*;
import java.nio.*;
import java.nio.file.*;
import java.security.*;
import java.security.interfaces.*;
import java.security.spec.*;
import java.math.*;
import java.util.*;
import java.util.regex.*;
import static java.nio.charset.StandardCharsets.US_ASCII;

/** Only fixed local DiLink reads. No externally supplied shell commands. */
final class LocalAdb implements Closeable {
    private final Socket socket = new Socket(Proxy.NO_PROXY);
    private DataInputStream in;
    private OutputStream out;
    private int channel;
    private volatile Socket bridge;
    private boolean viaServer, skipChecksum;
    final boolean modern;
    LocalAdb(){this(false);}
    LocalAdb(boolean modern){this.modern=modern;trace.append(mode(modern)).append(" ");}
    static String mode(boolean modern){return modern?"alternative/0x01000001":"standard/0x01000000";}

    final StringBuilder trace=new StringBuilder();
    private IOException problem(String reason){
        if(trace.length()<1200) trace.append(" error=").append(reason);
        return new IOException(reason);
    }
    String route(){return viaServer?"5037 → 5555":"5555";}
    public void close() throws IOException {
        try{socket.close();}finally{Socket b=bridge;if(b!=null)b.close();}
    }
    private Socket server(int timeout) throws IOException{
        Socket b=bridge=new Socket(Proxy.NO_PROXY);
        try{
            if(socket.isClosed()) throw new IOException();
            b.connect(new InetSocketAddress("127.0.0.1",5037),500);
            b.setSoTimeout(timeout);
            return b;
        }catch(IOException e){b.close();throw e;}
    }
    private static String read(Socket b,int n)throws IOException{
        byte[] bytes=new byte[n];
        new DataInputStream(b.getInputStream()).readFully(bytes);
        return new String(bytes,US_ASCII);
    }
    private void request(Socket b,String request)throws IOException{
        b.getOutputStream().write((String.format(Locale.ROOT,"%04x",request.length())+request).getBytes(US_ASCII));
        if(!"OKAY".equals(read(b,4))) throw problem("5037 rejected "+request.split(":")[0]);
    }
    private boolean authorizedLocal(){
        try(Socket b=server(1000)){
            request(b,"host:devices");
            int n=Integer.parseInt(read(b,4),16);
            if(n>0 && n<=4096)
                for(String line:read(b,n).split("\n"))
                    if(line.trim().equals("127.0.0.1:5555\tdevice")) return true;
        }catch(IOException|NumberFormatException e){trace.append("5037=").append(e.getClass().getSimpleName());}
        return false;
    }

    private static synchronized KeyPair identity(File dir) throws Exception {
        Path file = new File(dir,"local-adb.pk8").toPath();
        if (!Files.exists(file)) {
            KeyPairGenerator gen = KeyPairGenerator.getInstance("RSA");
            gen.initialize(2048);
            Path temp = Files.createTempFile(dir.toPath(),"adb",".tmp");
            Files.write(temp,gen.generateKeyPair().getPrivate().getEncoded());
            Files.move(temp,file,StandardCopyOption.ATOMIC_MOVE);
        }
        KeyFactory rsa = KeyFactory.getInstance("RSA");
        RSAPrivateKey key = (RSAPrivateKey)rsa.generatePrivate(new PKCS8EncodedKeySpec(Files.readAllBytes(file)));
        return new KeyPair(rsa.generatePublic(new RSAPublicKeySpec(key.getModulus(),RSAKeyGenParameterSpec.F4)),key);
    }
    private static ByteBuffer buffer(int size) {
        return ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN);
    }
    private static void limbs(ByteBuffer b, BigInteger x) {
        for(int i=0;i<64;i++,x=x.shiftRight(32)) b.putInt(x.intValue());
    }
    private static byte[] publicLine(RSAPublicKey key) {
        BigInteger n=key.getModulus();
        ByteBuffer b=buffer(524);
        b.putInt(64).putInt(-n.modInverse(BigInteger.ONE.shiftLeft(32)).intValue());
        limbs(b,n);
        limbs(b,BigInteger.ONE.shiftLeft(4096).mod(n));
        b.putInt(key.getPublicExponent().intValue());
        return (Base64.getEncoder().encodeToString(b.array())+" ChargeXplorer@local\0").getBytes(US_ASCII);
    }
    private static int sum(byte[] bytes) {
        int total=0;
        for(byte v:bytes) total+=v&255;
        return total;
    }
    private void send(String cmd,int a,int b,byte[] payload) throws IOException {
        int code=buffer(4).put(cmd.getBytes(US_ASCII)).getInt(0);
        out.write(buffer(24).putInt(code).putInt(a).putInt(b).putInt(payload.length)
                .putInt(sum(payload)).putInt(~code).array());
        out.write(payload);
        out.flush();
    }
    private int first,second;
    private byte[] data;
    private String receive() throws IOException {
        ByteBuffer h=buffer(24);
        in.readFully(h.array());
        int code=h.getInt();
        first=h.getInt(); second=h.getInt();
        int length=h.getInt(), check=h.getInt();
        if(length<0 || length>(modern?262144:65536) || h.getInt()!=~code) throw problem("header length="+length);
        data=new byte[length];
        in.readFully(data);
        String kind=new String(h.array(),0,4,US_ASCII);
        if(kind.equals("CNXN")){
            skipChecksum=modern && first>=0x01000001;
            trace.append(" peer=").append(Integer.toHexString(first)).append(" max=").append(second).append(" skipChecksum=").append(skipChecksum);
        }
        if(sum(data)!=check && !(modern && check==0 && (skipChecksum || kind.equals("AUTH")))) throw problem("checksum length="+length);
        return kind;
    }
    String stage="port 5555";
    void connect(File dir) throws Exception {
        connect(dir,true);
    }
    private void connect(File dir,boolean allowPrompt)throws Exception{
        if(!modern)trace.append("5037 probe ");
        if(!modern && authorizedLocal()){viaServer=true;trace.append("5037 local device OK");return;}
        trace.append(" direct 5555");
        socket.connect(new InetSocketAddress(InetAddress.getByAddress(new byte[]{127,0,0,1}),5555),modern?3000:1500);
        socket.setTcpNoDelay(true);
        stage="handshake";
        socket.setSoTimeout(modern?5000:3500);
        in=new DataInputStream(socket.getInputStream());
        out=socket.getOutputStream();
        trace.append(" TCP OK -> CNXN");
        send("CNXN",modern?0x01000001:0x01000000,modern?262144:4096,"host::\0".getBytes(US_ASCII));
        String reply=receive();trace.append(" ").append(reply);
        if(reply.equals("AUTH") && first==1 && data.length==20) {
            stage="authorization";
            if(!allowPrompt && !new File(dir,"local-adb.pk8").isFile())throw problem("authorization required");
            KeyPair pair=identity(dir);
            trace.append(" signature");
            // ADB supplies an already hashed challenge.
            Signature s=Signature.getInstance("NONEwithRSA");
            s.initSign(pair.getPrivate());
            s.update(new byte[]{48,33,48,9,6,5,43,14,3,2,26,5,0,4,20});
            s.update(data);
            send("AUTH",2,0,s.sign());
            reply=receive();trace.append(" ").append(reply);
            if(reply.equals("AUTH") && first==1) {
                if(!allowPrompt)throw problem("authorization required");
                trace.append(" public key sent, waiting");
                send("AUTH",3,0,publicLine((RSAPublicKey)pair.getPublic()));
                socket.setSoTimeout(60000);
                reply=receive();trace.append(" ").append(reply);
                socket.setSoTimeout(modern?5000:3500);
            }
        }
        if(reply.equals("STLS")) stage="ADB TLS";
        if(!reply.equals("CNXN")) throw problem("handshake");
    }
    String check(File dir){
        long start=System.nanoTime();
        String result;
        try{
            connect(dir,false);
            trace.append(" route=").append(route()).append(" connect_ms=").append((System.nanoTime()-start)/1000000);
            Map<String,String> data=poll(true);
            result=(data.containsKey("soc")?"SOC OK":"SOC missing: "+stage)+" values="+data;
        }catch(Exception e){
            result=stage+" "+e.getClass().getSimpleName();
        }finally{try{close();}catch(IOException ignored){}}
        return mode(modern)+" "+result+" total_ms="+(System.nanoTime()-start)/1000000+"\n  "+trace+"\n  "+words;
    }
    private enum Signal {
        soc(1014,0x4A505038,true,0,100), soh(1014,0x44400028,false,1,100),
        total(1014,0x3D906030,true,0,10000000), session(1009,0x27C00018,true,0,1000),
        remaining(1005,0x34A00010,true,0,1000), pack(1009,0x44400008,false,1,1000),
        min(1014,0x44700010,false,-40,80), max(1014,0x44700020,false,-40,80),
        odo(1014,0x4A502010,false,0,5000000), outside(1000,0x40400038,false,-50,80),
        lowMv(1014,1147142160,false,500,5500),highMv(1014,1147142192,false,500,5500);
        final int service,id,lo,hi;
        final boolean real;
        Signal(int svc,int fid,boolean f,int l,int h){service=svc;id=fid;real=f;lo=l;hi=h;}
    }
    private static final Pattern RESULT=Pattern.compile("Parcel\\(\\s*(?:0x00000000:\\s*)?00000000\\s+([0-9a-fA-F]{8})\\b");
    static String decode(String key,String reply) {
        Signal s=Signal.valueOf(key);
        Matcher m=RESULT.matcher(reply);
        if(!m.find()) return null;
        int bits=(int)Long.parseLong(m.group(1),16);
        double v=bits;
        if(s.real) v=Float.intBitsToFloat(bits);
        if(s==Signal.min || s==Signal.max) v-=40;
        if(s==Signal.odo) v/=10;
        if(!Double.isFinite(v) || v<s.lo || v>s.hi || (v!=0 && Math.abs(v)<0.00001)) return null;
        return BigDecimal.valueOf(v).setScale(3,RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }
    final StringBuilder words=new StringBuilder();
    Map<String,String> poll(boolean battery) throws IOException {
        words.setLength(0);
        stage="reading autoservice";
        Map<String,String> values=new LinkedHashMap<>();
        StringBuilder script=new StringBuilder("shell:echo CXREADY");
        for(Signal s:Signal.values()){
            if(!battery && (s==Signal.lowMv || s==Signal.highMv)) continue;
            script.append("; echo CX_").append(s.name()).append("; service call autoservice ")
                .append(s.real?7:5).append(" i32 ").append(s.service).append(" i32 ").append(s.id);
        }
        script.append("; echo CX_DONE");
        String response=shell(script.toString(),6500);
        words.append("bytes=").append(response.length()).append(" shell=").append(response.contains("CXREADY")).append(" ");
        if(!response.contains("CX_DONE")) throw problem("incomplete shell");
        for(String part:response.split("CX_")){
            int pos=part.indexOf('\n');
            if(pos<0) continue;
            Signal s;
            try{s=Signal.valueOf(part.substring(0,pos).trim());}catch(IllegalArgumentException ignored){continue;}
            String raw=part.substring(pos+1);
            Matcher m=RESULT.matcher(raw);
            words.append(s.name()).append('/').append(s.id).append('=').append(m.find()?m.group(1):
                raw.contains("ermission")?"denied":raw.trim().isEmpty()?"empty":"invalid").append(' ');
            String value=decode(s.name(),raw);
            if(value==null && s==Signal.soc) {
                if(raw.contains("Permission Denial") || raw.contains("Permission denied")) stage="autoservice access denied";
                else if(raw.contains("not found") || raw.contains("does not exist")) stage="autoservice not found";
                else stage=raw.trim().isEmpty()?"empty autoservice response":"unknown autoservice response";
            }
            if(value!=null) values.put(s.name(),value);
        }
        return values;
    }

    private String shell(String command,int timeout)throws IOException{
        if(viaServer){
            try(Socket b=server(timeout)){
                request(b,"host:transport:127.0.0.1:5555");
                request(b,command);
                ByteArrayOutputStream response=new ByteArrayOutputStream();
                byte[] buf=new byte[4096];
                for(int n;(n=b.getInputStream().read(buf))!=-1;){
                    if(response.size()+n>65536) throw new IOException();
                    response.write(buf,0,n);
                }
                return response.toString("US-ASCII");
            }
        }
        socket.setSoTimeout(timeout);
        int local=++channel;
        words.append("OPEN=").append(local).append(" ");
        String req=command+"\0";
        send("OPEN",local,0,req.getBytes(US_ASCII));
        StringBuilder result=new StringBuilder();
        int remote=0;
        for(int i=0;;i++) {
            if(i>128 || result.length()>65536) throw new IOException();
            String cmd=receive();
            if(i<10) words.append(cmd).append("/").append(data.length).append(" ");
            if(second!=local){
                if(second>0 && second<local && (cmd.equals("CLSE") || cmd.equals("OKAY"))) continue;
                throw problem(cmd+" channel="+second+" expected="+local);
            }
            if(remote!=0 && remote!=first && !(cmd.equals("CLSE") && first==0)) throw problem(cmd+" remote="+first+" expected="+remote);
            if(cmd.equals("CLSE")) {
                if(remote==0) throw problem("OPEN rejected");
                send("CLSE",local,remote,new byte[0]);
                break;
            }
            if(cmd.equals("OKAY") && remote==0) remote=first;
            else if(cmd.equals("WRTE") && remote!=0) {
                result.append(new String(data,US_ASCII));
                send("OKAY",local,remote,new byte[0]);
            } else throw problem("unexpected "+cmd);
        }
        return result.toString();
    }
}
