package net.skyworld.tcf;

import java.util.Locale;

final class Values {
    static double speed(String text){
        return finite(signedSpeed(text),0,100);
    }
    static double signedSpeed(String text){
        String s=text.trim().toLowerCase(Locale.ROOT).replace(" ","").replace(',','.');double factor=1;
        for(String unit:new String[]{"km/h","kmphr","kmph","kmh","mi/h","mph","mphr","ft/s","m/s","b/t","m/t"})if(s.endsWith(unit)){factor=switch(unit){case "km/h","kmphr","kmph","kmh"->1.0/72;case "mi/h","mph","mphr"->1609.344/72000;case "ft/s"->1.0/3.28/20;case "m/s"->1.0/20;default->1;};s=s.substring(0,s.length()-unit.length());break;}
        return finite(Double.parseDouble(s)*factor,-100,100);
    }
    static double seconds(String text){
        String s=text.trim().toLowerCase(Locale.ROOT);if(s.isEmpty())return 0;
        double factor=1;if(s.endsWith("ms")){s=s.substring(0,s.length()-2);factor=.001;}else if(s.endsWith("s"))s=s.substring(0,s.length()-1);else if(s.endsWith("m")){s=s.substring(0,s.length()-1);factor=60;}
        if(s.contains(":")){String[] p=s.split(":");double result=0;for(String v:p)result=result*60+finite(Double.parseDouble(v),0,3600);return finite(result,0,86400);}
        return finite(Double.parseDouble(s)*factor,0,86400);
    }
    static double finite(double value,double min,double max){if(!Double.isFinite(value)||value<min||value>max)throw new IllegalArgumentException("Out of range: "+value);return value;}
}
