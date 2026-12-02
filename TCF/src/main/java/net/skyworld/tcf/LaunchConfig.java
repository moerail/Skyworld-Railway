package net.skyworld.tcf;
import java.util.Locale;

/** Ordinary TC LauncherConfig units and function selection. */
record LaunchConfig(double distance,int ticks,double acceleration,boolean linear) {
    static LaunchConfig automatic(){return new LaunchConfig(-1,-1,-1,false);}
    static LaunchConfig distance(double value){return new LaunchConfig(value,-1,-1,false);}
    static LaunchConfig parse(String text){
        String s=text.trim().toLowerCase(Locale.ROOT).replace(" ","").replace(',','.');if(s.isEmpty())return automatic();
        boolean linear=s.lastIndexOf('l')>s.lastIndexOf('b');s=s.replace("l","").replace("b","");
        if(s.contains("/")){
            double value;String number=s.substring(0,s.indexOf('/'));String unit=s.substring(s.indexOf('/'));
            if(unit.equals("/tt")||unit.equals("/t/t"))value=Double.parseDouble(number.replaceAll("[a-zA-Z]", ""));
            else if(unit.equals("/ss")||unit.equals("/s/s"))value=Double.parseDouble(number.replaceAll("[a-zA-Z]", ""))/400;
            else if(unit.equals("m/s/s")||unit.equals("m/ss"))value=Double.parseDouble(number.replaceAll("[a-zA-Z]", ""))/400;
            else { // Full physical units, such as 5m/s/s and 18km/h/s.
                int slash=s.lastIndexOf('/');String velocity=s.substring(0,slash);String denominator=s.substring(slash+1);
                value=Values.signedSpeed(velocity)/(denominator.equals("s")?20:denominator.equals("t")?1:Double.NaN);
            }
            return new LaunchConfig(-1,-1,Values.finite(value,0,100),linear);
        }
        if(s.endsWith("g"))return new LaunchConfig(-1,-1,Values.finite(Double.parseDouble(s.substring(0,s.length()-1))*.024525,0,100),linear);
        int ticks=-1;
        if(s.endsWith("ms"))ticks=(int)Math.ceil(Double.parseDouble(s.substring(0,s.length()-2))*.02);
        else if(s.endsWith("t"))ticks=(int)Math.ceil(Double.parseDouble(s.substring(0,s.length()-1)));
        else if(s.endsWith("s"))ticks=(int)Math.ceil(Double.parseDouble(s.substring(0,s.length()-1))*20);
        else if(s.endsWith("m"))ticks=(int)Math.ceil(Double.parseDouble(s.substring(0,s.length()-1))*1200);
        if(ticks>=0){Values.finite(ticks,0,72000);return new LaunchConfig(-1,ticks,-1,linear);}
        return new LaunchConfig(Values.finite(Double.parseDouble(s),0,512),-1,-1,linear);
    }
    boolean hasDistance(){return distance>=0;}boolean hasDuration(){return ticks>=0;}boolean hasAcceleration(){return acceleration>=0;}
    double getDistance(){return distance;}int getDuration(){return ticks;}double getAcceleration(){return acceleration;}
}
