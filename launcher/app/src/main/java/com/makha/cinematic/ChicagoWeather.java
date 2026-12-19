package com.makha.cinematic;

import java.net.URL;
import java.net.HttpURLConnection;
import java.io.InputStream;
import java.io.ByteArrayOutputStream;
import java.util.Calendar;
import java.util.TimeZone;
import org.json.JSONObject;
import android.graphics.Color;

/** City-level weather only. No device location, API key or background service. */
final class ChicagoWeather {
    static final class Snapshot {
        final int temperature,code;
        final long received=System.currentTimeMillis();
        Snapshot(int temperature,int code){this.temperature=temperature;this.code=code;}
        String label(){return "Chicago  ·  "+temperature+"°F  ·  "+condition(code);}
    }
    static Snapshot fetch(){
        HttpURLConnection c=null;
        try {
            c=(HttpURLConnection)new URL("https://api.open-meteo.com/v1/forecast?latitude=41.8781&longitude=-87.6298&current=temperature_2m,weather_code&temperature_unit=fahrenheit&timezone=America%2FChicago").openConnection();
            c.setConnectTimeout(5000);c.setReadTimeout(5000);
            if(c.getResponseCode()!=200)return null;
            try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
                byte[] b=new byte[4096];int n;while((n=in.read(b))!=-1){if(out.size()+n>65536)return null;out.write(b,0,n);}
                JSONObject v=new JSONObject(out.toString("UTF-8")).getJSONObject("current");
                return new Snapshot((int)Math.round(v.getDouble("temperature_2m")),v.getInt("weather_code"));
            }
        }catch(Exception ignored){return null;}finally{if(c!=null)c.disconnect();}
    }
    static String condition(int code){
        if(code==0)return "Clear";if(code<=2)return "Partly cloudy";if(code==3)return "Overcast";
        if(code==45||code==48)return "Fog";if(code>=71&&code<=77||code==85||code==86)return "Snow";
        if(code>=95)return "Thunderstorm";if(code>=51&&code<=67||code>=80&&code<=82)return "Rain";return "Cloudy";
    }
    static int tint(Snapshot snapshot){
        int hour=Calendar.getInstance(TimeZone.getTimeZone("America/Chicago")).get(Calendar.HOUR_OF_DAY);
        int base=hour<6||hour>=21?Color.argb(100,8,16,48):hour<10?Color.argb(35,255,167,85):hour<17?Color.argb(12,210,232,255):Color.argb(42,35,56,104);
        if(snapshot!=null){String c=condition(snapshot.code);if(c.equals("Snow"))return Color.argb(hour<6||hour>=21?85:50,135,163,192);if(c.equals("Rain")||c.equals("Thunderstorm")||c.equals("Fog"))return Color.argb(68,40,60,78);}
        return base;
    }
}
