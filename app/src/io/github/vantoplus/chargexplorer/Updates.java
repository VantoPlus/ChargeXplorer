// Copyright (c) 2026 VantoPlus
// SPDX-License-Identifier: MIT
package io.github.vantoplus.chargexplorer;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.net.Uri;
import android.provider.Settings;
import java.io.*;
import java.net.URL;
import java.security.MessageDigest;
import java.util.*;
import javax.net.ssl.HttpsURLConnection;
import org.json.*;

// Only user-initiated, in-app updates from the production repository.
final class Updates {
    static final String REPO="VantoPlus/ChargeXplorer", FILE="ChargeXplorer-update.apk";
    static final String WEB="https://github.com/"+REPO+"/releases";
    static final String API="https://api.github.com/repos/"+REPO+"/releases";
    private static final java.util.concurrent.atomic.AtomicBoolean busy=new java.util.concurrent.atomic.AtomicBoolean();
    static void get(String link,OutputStream out,int cap)throws Exception{
        URL url=new URL(link);
        for(int redirects=0;redirects<5;redirects++){
            String host=url.getHost();
            if(!"https".equals(url.getProtocol())||url.getUserInfo()!=null||
                !(host.equals("api.github.com")||host.equals("github.com")||host.equals("release-assets.githubusercontent.com")||
                  host.equals("objects.githubusercontent.com")))throw new IOException();
            HttpsURLConnection c=(HttpsURLConnection)url.openConnection();
            try{
                c.setInstanceFollowRedirects(false);c.setConnectTimeout(12000);c.setReadTimeout(30000);
                c.setRequestProperty("User-Agent","ChargeXplorer/"+AppInfo.VERSION);
                int code=c.getResponseCode();
                if(code>=300&&code<400){url=new URL(url,c.getHeaderField("Location"));continue;}
                if(code!=200)throw new IOException();
                try(InputStream input=c.getInputStream()){
                    byte[] buf=new byte[16384];int n;
                    while((n=input.read(buf))!=-1){cap-=n;if(cap<0)throw new IOException();out.write(buf,0,n);}
                    return;
                }
            }finally{c.disconnect();}
        }
        throw new IOException();
    }
    static long version(String value){
        String[] parts=value.replaceFirst("^[vV]","").split("[-+]",2)[0].split("[.]");
        if(parts.length!=3)return -1;
        long v=0;
        for(String p:parts){if(!p.matches("[0-9]{1,5}"))return -1;v=v*100000+Long.parseLong(p);}
        return v;
    }
    static void check(Dashboard a){
        if(!busy.compareAndSet(false,true))return;
        a.message(a.getString(R.string.cx_update)+"…");
        new Thread(()->{
            try{
                ByteArrayOutputStream b=new ByteArrayOutputStream();get(API+"?per_page=20",b,2097152);
                JSONArray list=new JSONArray(b.toString("UTF-8"));
                long best=version(AppInfo.VERSION);
                JSONObject found=null;String tag="";
                for(int i=0;i<list.length();i++){
                    JSONObject release=list.getJSONObject(i);
                    String t=release.getString("tag_name");long v=version(t);
                    if(release.optBoolean("draft")||v<=best||!t.matches("v?[0-9]+[.][0-9]+[.][0-9]+(-Public-Preview)?"))continue;
                    JSONArray assets=release.getJSONArray("assets");
                    for(int j=0;j<assets.length();j++){
                        JSONObject f=assets.getJSONObject(j);
                        String name=f.getString("name");
                        if(name.matches("ChargeXplorer-[0-9.]+(-Public-Preview)?[.]apk")&&f.getString("browser_download_url").equals(WEB+"/download/"+t+"/"+name)){
                            best=v;found=f;tag=t;break;
                        }
                    }
                }
                JSONObject asset=found;String next=tag;
                a.runOnUiThread(()->{
                    if(a.isFinishing()||a.isDestroyed())return;
                    if(asset==null){a.message(a.getString(R.string.cx_latest));return;}
                    new AlertDialog.Builder(a).setTitle("ChargeXplorer "+next)
                        .setMessage(AppInfo.VERSION+" → "+next+"\n"+asset.optString("name"))
                        .setPositiveButton(R.string.cx_install,(d,i)->download(a,asset,next))
                        .setNegativeButton(android.R.string.cancel,null).show();
                });
            }catch(Exception ex){fail(a);}finally{busy.set(false);}
        },"CX-releases").start();
    }
    static void fail(Dashboard a){a.runOnUiThread(()->a.message(a.getString(R.string.cx_failed)));}
    static void download(Dashboard a,JSONObject f,String tag){
        if(!busy.compareAndSet(false,true))return;
        a.message(a.getString(R.string.cx_install)+"…");
        new Thread(()->{
            File tmp=new File(a.getCacheDir(),"update-part.apk");
            try{
                MessageDigest md=MessageDigest.getInstance("SHA-256");
                try(OutputStream stream=new java.security.DigestOutputStream(new FileOutputStream(tmp),md)){
                    get(f.getString("browser_download_url"),stream,30000000);
                }
                if(tmp.length()!=f.getLong("size"))throw new IOException();
                String digest=f.optString("digest","");
                StringBuilder hex=new StringBuilder("sha256:");
                for(byte x:md.digest())hex.append(String.format(Locale.ROOT,"%02x",x&255));
                if(digest.startsWith("sha256:")&&!digest.equalsIgnoreCase(hex.toString()))throw new IOException();
                verify(a,tmp,tag);
                if(!tmp.renameTo(new File(a.getCacheDir(),FILE)))throw new IOException();
                a.runOnUiThread(()->install(a,tag));
            }catch(Exception ex){fail(a);}finally{tmp.delete();busy.set(false);}
        },"CX-apk").start();
    }
    @SuppressWarnings("deprecation")
    static void verify(Activity a,File file,String tag)throws Exception{
        PackageManager pm=a.getPackageManager();
        PackageInfo me=pm.getPackageInfo(a.getPackageName(),PackageManager.GET_SIGNATURES);
        PackageInfo apk=pm.getPackageArchiveInfo(file.getPath(),PackageManager.GET_SIGNATURES);
        if(apk==null||!me.packageName.equals(apk.packageName)||apk.versionCode<=me.versionCode||
            version(apk.versionName)!=version(tag)||me.signatures==null||me.signatures.length!=1||
            !Arrays.equals(me.signatures,apk.signatures))throw new IOException();
    }
    static void install(Dashboard a,String tag){
        try{
            if(a.isFinishing()||a.isDestroyed())return;
            verify(a,new File(a.getCacheDir(),FILE),tag);
            if(!a.getPackageManager().canRequestPackageInstalls()){
                a.pendingUpdate=tag;
                a.startActivityForResult(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+a.getPackageName())),19);return;
            }
            a.startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(ReportProvider.report(FILE),"application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
        }catch(Exception e){fail(a);}
    }
}
