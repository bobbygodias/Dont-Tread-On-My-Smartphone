package org.enterprise.sostoque;
/** Process-local one-use qualification. Timeout applies ONLY to activity handoff. */
final class KnockTestTicket {
    private String id;
    private long detected=-1;
    synchronized void begin(String token){id=token;detected=-1;}
    synchronized boolean detect(String token,long now){
        if(token==null||!token.equals(id)||detected>=0||now<0)return false;
        detected=now;return true;
    }
    synchronized boolean pending(String token,long now){
        return token!=null&&token.equals(id)&&detected>=0&&now>=detected&&now-detected<=12000;
    }
    synchronized boolean consume(String token,long now,boolean awake,boolean locked){
        if(!awake||!locked||!pending(token,now))return false;
        cancel();return true;
    }
    synchronized void cancel(){id=null;detected=-1;}
}
