package org.telegram.messenger;

import android.content.Context;
import android.content.SharedPreferences;
import androidx.biometric.BiometricManager;
import androidx.biometric.BiometricPrompt;
import androidx.core.content.ContextCompat;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.LaunchActivity;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Map;

/** Device-local UI lock, inspired by AlkuGram. Fails closed when authentication is unavailable. Not encryption. */
public final class VibeGramChatPrivacy {
    public static final int LOCKED=1, HIDDEN=2;
    private static final HashSet<String> unlocked=new HashSet<>();
    private static int epoch;
    private static final java.util.HashMap<String,java.util.Set<Long>> hiddenCache = new java.util.HashMap<>();
    private static SharedPreferences prefs() { return ApplicationLoader.applicationContext.getSharedPreferences("vibegram_chat_privacy", Context.MODE_PRIVATE); }
    private static String prefix(int account) { return UserConfig.getInstance(account).getClientUserId()+":"; }
    private static String key(int account,long id) { return prefix(account)+id; }
    public static int rules(int account,long id) {
        return id==0 || ApplicationLoader.applicationContext==null ? 0 : prefs().getInt(key(account,id),0);
    }
    public static boolean protectedChat(int account,long id) { return (rules(account,id)&(LOCKED|HIDDEN))!=0; }
    public static synchronized boolean needsUnlock(int account,long id) { return protectedChat(account,id) && !unlocked.contains(key(account,id)); }
    public static synchronized void unlock(int account,long id) { unlocked.add(key(account,id)); }
    public static synchronized void lock(int account,long id) { unlocked.remove(key(account,id)); }
    public static synchronized void lockAll() { unlocked.clear(); epoch++; }
    public static synchronized int epoch() { return epoch; }
    public static void toggle(int account,long id,int flag) {
        if(id==0 || UserConfig.getInstance(account).getClientUserId()==0)return;
        int next=rules(account,id)^flag;
        if(next==0)prefs().edit().remove(key(account,id)).apply();
        else prefs().edit().putInt(key(account,id),next).apply();
        synchronized(VibeGramChatPrivacy.class) { hiddenCache.remove(prefix(account)); }
        lock(account,id);
        NotificationCenter.getInstance(account).postNotificationName(NotificationCenter.dialogsNeedReload);
    }
    private static synchronized java.util.Set<Long> hiddenSet(int account) {
        if(ApplicationLoader.applicationContext==null)return java.util.Collections.emptySet();
        String prefix=prefix(account);
        java.util.Set<Long> cached=hiddenCache.get(prefix);
        if(cached!=null)return cached;
        HashSet<Long> ids=new HashSet<>();
        for(Map.Entry<String,?> entry:prefs().getAll().entrySet()) {
            if(entry.getKey().startsWith(prefix) && entry.getValue() instanceof Integer && (((Integer)entry.getValue())&HIDDEN)!=0) {
                try { ids.add(Long.parseLong(entry.getKey().substring(prefix.length()))); } catch(NumberFormatException ignored){}
            }
        }
        java.util.Set<Long> result=java.util.Collections.unmodifiableSet(ids);
        hiddenCache.put(prefix,result);
        return result;
    }
    public static ArrayList<Long> hidden(int account) {
        ArrayList<Long> ids=new ArrayList<>(hiddenSet(account));
        java.util.Collections.sort(ids);
        return ids;
    }
    public static ArrayList<TLRPC.Dialog> filter(int account,ArrayList<TLRPC.Dialog> source) {
        java.util.Set<Long> hidden=hiddenSet(account);
        if(hidden.isEmpty() || source==null)return source;
        ArrayList<TLRPC.Dialog> result=null;
        for(int i=0;i<source.size();i++) {
            TLRPC.Dialog dialog=source.get(i);
            if(dialog!=null && hidden.contains(dialog.id)) {
                if(result==null) { result=new ArrayList<>(source.size()); result.addAll(source.subList(0,i)); }
            } else if(result!=null) result.add(dialog);
        }
        return result==null?source:result;
    }
    public interface Result { void accept(boolean ok); }
    public static void authenticate(String reason,Result callback) {
        LaunchActivity activity=LaunchActivity.instance;
        if(activity==null || activity.isFinishing() || activity.isDestroyed()){callback.accept(false);return;}
        int allowed=BiometricManager.Authenticators.BIOMETRIC_WEAK|BiometricManager.Authenticators.DEVICE_CREDENTIAL;
        try {
            if(BiometricManager.from(activity).canAuthenticate(allowed)!=BiometricManager.BIOMETRIC_SUCCESS) {
                android.widget.Toast.makeText(activity,"Gerätesperre oder Biometrie einrichten. Zugriff verweigert.",android.widget.Toast.LENGTH_LONG).show();
                callback.accept(false);return;
            }
            BiometricPrompt prompt=new BiometricPrompt(activity,ContextCompat.getMainExecutor(activity),new BiometricPrompt.AuthenticationCallback(){
                @Override public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult result){callback.accept(true);}
                @Override public void onAuthenticationError(int code,CharSequence error){callback.accept(false);}
            });
            prompt.authenticate(new BiometricPrompt.PromptInfo.Builder().setTitle("VibeGram Chatschutz").setSubtitle(reason).setAllowedAuthenticators(allowed).build());
        } catch(Exception e){FileLog.e(e);callback.accept(false);}
    }
    private VibeGramChatPrivacy(){}
}
