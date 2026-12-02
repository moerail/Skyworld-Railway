package net.skyworld.skytrain;
import java.util.*;
import java.nio.file.*;
import java.util.logging.*;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import org.bukkit.configuration.file.YamlConfiguration;

public final class SalRestartPersistenceTest {
    public static void main(String[] args)throws Exception{
        var yaml=new YamlConfiguration();try(var reader=new InputStreamReader(SalRestartPersistenceTest.class.getResourceAsStream("/vehicles/minecraft-comfort.yml"),StandardCharsets.UTF_8)){yaml.load(reader);}
        var profile=VehicleProfile.parse("minecraft-comfort",yaml);var settings=new TrainSettings(YamlConfiguration::new,()->profile,()->1.);
        var root=Files.createTempDirectory("sal-restart-persistence");var trains=new HashMap<UUID,Train>();var names=new HashMap<String,UUID>();var carts=new HashMap<UUID,UUID>();var templates=new HashMap<String,SavedTrainDefinition>();
        var logger=Logger.getAnonymousLogger();logger.setLevel(Level.OFF);
        var store=new TrainPersistence(root.toFile(),logger,settings,trains,names,carts,templates);
        var active=AutomaticRestartStateTest.train();active.tims.restore(active.members(),false,null,null);active.operatingMode=OperatingMode.FS;active.automaticRestart.managed(false,null);trains.put(active.id(),active);
        var parked=AutomaticRestartStateTest.train();parked.tims.restore(parked.members(),false,null,null);parked.automaticRestart.managed(true,new AutomaticRestartState.Target("world",1,64,2,"D/L",.75));trains.put(parked.id(),parked);
        var trip=AutomaticRestartStateTest.train();trip.operatingMode=OperatingMode.TR;trip.automaticRestart.managed(false,null);trains.put(trip.id(),trip);
        var postTrip=AutomaticRestartStateTest.train();postTrip.operatingMode=OperatingMode.PT;postTrip.automaticRestart.managed(false,null);trains.put(postTrip.id(),postTrip);
        var transientTrip=AutomaticRestartStateTest.train();transientTrip.automaticRestart.managed(false,null);
        AutomaticTimsRestartTest.fault(transientTrip,"TIMS_STALE",true,System.currentTimeMillis());trains.put(transientTrip.id(),transientTrip);
        store.save();store.load();
        var restored=trains.get(active.id());assert restored.automaticRestart.pending&&restored.automaticRestart.allowStartupAck&&restored.operatingMode==OperatingMode.SB;
        assert restored.powerNotch==0&&restored.brakeNotch==7&&restored.activeAtp.remainingMeters()==null;
        assert trains.get(parked.id()).automaticRestart.target.equals(parked.automaticRestart.target)&&trains.get(parked.id()).automaticRestart.parked;
        assert trains.get(trip.id()).operatingMode==OperatingMode.TR&&!trains.get(trip.id()).automaticRestart.allowStartupAck;
        assert trains.get(postTrip.id()).operatingMode==OperatingMode.PT&&!trains.get(postTrip.id()).automaticRestart.allowStartupAck;
        var recovered=trains.get(transientTrip.id());assert recovered.operatingMode==OperatingMode.TR&&recovered.integrityTrip
            &&"TIMS_STALE".equals(recovered.integrityTripReason)&&recovered.automaticRestart.allowStartupAck;
        var ticket=restored.automaticRestart.ticket;store.save();store.load();assert !ticket.equals(trains.get(active.id()).automaticRestart.ticket);
        System.out.println("PASS actual YAML SAL provenance/berth roundtrip, persistent TR/PT, reset FS/MA and per-boot tickets");
    }
}
