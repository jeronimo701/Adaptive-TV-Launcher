package app.adaptivetv.launcher;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;

final class VpnSupport {
    static final String WIREGUARD="com.wireguard.android",PERMISSION=WIREGUARD+".permission.CONTROL_TUNNELS";
    private final Activity activity;private String error="Выберите VPN в настройках";
    VpnSupport(Activity activity){this.activity=activity;}
    String error(){return error;}
    /** 1: external app needs a return; 2: an API request was sent, still must await VPN. */
    int connect(){SharedPreferences prefs=activity.getSharedPreferences("launcher",Activity.MODE_PRIVATE);String app=prefs.getString("vpnApp","");
        try{
            if(app.isEmpty())throw new IllegalStateException("Выберите VPN-приложение в настройках");
            if(prefs.getString("vpnMode","open").equals("wireguard")){
                if(!app.equals(WIREGUARD))throw new IllegalStateException("Для этого режима выберите WireGuard");String tunnel=prefs.getString("vpnTunnel","").trim();if(tunnel.isEmpty())throw new IllegalStateException("Укажите имя туннеля WireGuard");
                activity.getPackageManager().getApplicationInfo(WIREGUARD,0);if(activity.checkSelfPermission(PERMISSION)!=PackageManager.PERMISSION_GRANTED)throw new IllegalStateException("Разрешите управление WireGuard в настройках VPN лаунчера");
                activity.sendBroadcast(new Intent(WIREGUARD+".action.SET_TUNNEL_UP").setPackage(WIREGUARD).putExtra("tunnel",tunnel));return 2;
            }
            Intent launch=activity.getPackageManager().getLeanbackLaunchIntentForPackage(app);if(launch==null)launch=activity.getPackageManager().getLaunchIntentForPackage(app);if(launch==null)throw new IllegalStateException("Выбранное VPN-приложение недоступно");activity.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));return 1;
        }catch(Exception failure){error=failure.getMessage()==null?"Не удалось запустить VPN":failure.getMessage();return 0;}
    }
}
