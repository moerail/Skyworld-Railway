package net.skyworld.skytrain;
import java.util.*;
import java.nio.file.*;
import java.util.logging.*;
import org.bukkit.configuration.file.YamlConfiguration;

public final class TcPhysicalBoundaryTest {
    public static void main(String[] args)throws Exception{
        var t=new Train(UUID.randomUUID(),"tc",.4,1,1.1);for(int i=0;i<3;i++)t.addMember(UUID.randomUUID());
        for(int i=0;i<3;i++){var id=t.members().get(i);t.snapshot(id,new MemberSnapshot(id,"world",10-i*1.1,64,.5,1000));}
        t.tims.restore(t.members(),true,null,"RESTORED_HOLD");t.operatingMode=OperatingMode.TR;
        assert GameplayRuntime.adoptionReady(t,1000):"Railway TIMS/TR cannot gate the TC physics build";
        assert !GameplayRuntime.adoptionReady(t,2001):"Actual stale members still block motion";
        var last=t.members().getLast();t.snapshot(last,new MemberSnapshot(last,"world",100,64,.5,1000));assert !GameplayRuntime.adoptionReady(t,1000):"Separated carts cannot be driven as a coherent consist";
        t.snapshot(last,new MemberSnapshot(last,"world",7.8,64,.5,1000));t.emergencyBrake=true;assert !GameplayRuntime.adoptionReady(t,1000);t.emergencyBrake=false;
        var yaml=new YamlConfiguration();try(var in=new java.io.InputStreamReader(TcPhysicalBoundaryTest.class.getResourceAsStream("/vehicles/minecraft-comfort.yml"),java.nio.charset.StandardCharsets.UTF_8)){yaml.load(in);}
        var profile=VehicleProfile.parse("minecraft-comfort",yaml);var settings=new TrainSettings(YamlConfiguration::new,()->profile,()->1.);
        var trains=new HashMap<UUID,Train>();trains.put(t.id(),t);t.driverEmergencyHold=true;t.manualTakeover=true;t.properties().destination="Depot";
        var folder=Files.createTempDirectory("stf-tc-").toFile();var store=new TrainPersistence(folder,Logger.getAnonymousLogger(),settings,trains,new HashMap<>(),new HashMap<>(),new HashMap<>());
        store.save();store.load();var restored=trains.get(t.id());assert restored.operatingMode==OperatingMode.SB&&restored.protectionMode==ProtectionMode.BYPASS&&!restored.driverEmergencyHold&&!restored.driveControlEnabled&&!restored.moving&&restored.targetSpeed==0;
        assert restored.members().equals(t.members())&&restored.properties().destination.equals("Depot");
        var file=new java.io.File(folder,"trains.yml");var legacy=YamlConfiguration.loadConfiguration(file);
        legacy.set("tc-physics-format",null);legacy.set("trains."+t.id()+".max-speed",settings.legacyDefaultMaxSpeed());legacy.save(file);store.load();
        assert trains.get(t.id()).maxSpeed==.4:"Old inherited railway ceiling migrates to TC default";
        legacy.set("trains."+t.id()+".max-speed",.65);legacy.save(file);store.load();assert trains.get(t.id()).maxSpeed==.65:"Explicit custom ceiling survives migration";
        trains.get(t.id()).maxSpeed=settings.legacyDefaultMaxSpeed();store.save();store.load();assert trains.get(t.id()).maxSpeed==settings.legacyDefaultMaxSpeed():"New-format explicit high ceiling survives restart";
        System.out.println("PASS TC physical-only adoption, actual freshness/separation/emergency guards and metadata-preserving railway-state isolation on restart");
    }
}
