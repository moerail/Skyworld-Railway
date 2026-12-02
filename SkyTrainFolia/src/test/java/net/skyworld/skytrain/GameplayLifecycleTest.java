package net.skyworld.skytrain;

import java.util.UUID;

public final class GameplayLifecycleTest {
    public static void main(String[] args)throws Exception{
        var t=new Train(UUID.randomUUID(),"gameplay",.8,1,1.5);
        t.moving=true;t.targetSpeed=.8;t.powerNotch=4;t.seedCurrentSpeed(.5);t.operatingMode=OperatingMode.TR;t.emergencyBrake=true;t.driverEmergencyHold=true;
        GameplayRuntime.hold(t,"PROVIDER_LOST");
        assert !t.moving&&t.targetSpeed==0&&t.powerNotch==0&&t.brakeNotch==7&&t.currentSpeed()==0;
        assert t.operatingMode==OperatingMode.TR&&t.emergencyBrake&&t.driverEmergencyHold:"Provider stop must preserve independent protection";
        assert t.motionStopReason.equals("PROVIDER_LOST");
        assert net.skyworld.skytrain.api.GameplayEngine.CONTRACT==1;
        var free=AutomaticRestartStateTest.train();free.tims.restore(free.members(),false,null,null);
        for(long at=1000;at<=3400;at+=200)AutomaticRestartStateTest.sample(free,at);
        assert GameplayRuntime.adoptionReady(free,3400);
        free.seedCurrentSpeed(.12);assert GameplayRuntime.adoptionReady(free,3400):"Healthy free motion can be adopted without stopping a pushed TC train";
        free.protectionMode=ProtectionMode.ISOLATED;assert !GameplayRuntime.adoptionReady(free,3400);free.protectionMode=ProtectionMode.ACTIVE;
        free.operatingMode=OperatingMode.TR;assert !GameplayRuntime.adoptionReady(free,3400);free.operatingMode=OperatingMode.SB;
        assert !GameplayRuntime.adoptionReady(free,4501):"Stale members cannot be adopted";
        var yaml=new org.bukkit.configuration.file.YamlConfiguration();
        try(var in=new java.io.InputStreamReader(GameplayLifecycleTest.class.getResourceAsStream("/vehicles/minecraft-comfort.yml"),java.nio.charset.StandardCharsets.UTF_8)){yaml.load(in);}
        var profile=VehicleProfile.parse("minecraft-comfort",yaml);
        var settings=new TrainSettings(org.bukkit.configuration.file.YamlConfiguration::new,()->profile,()->1.);
        var root=java.nio.file.Files.createTempDirectory("tcf-restart-");var trains=new java.util.HashMap<UUID,Train>();
        var store=new TrainPersistence(root.toFile(),java.util.logging.Logger.getAnonymousLogger(),settings,trains,new java.util.HashMap<>(),new java.util.HashMap<>(),new java.util.HashMap<>());
        for(var mode:new OperatingMode[]{OperatingMode.SB,OperatingMode.TR,OperatingMode.PT}){
            var active=new Train(UUID.randomUUID(),"test-"+mode,.8,1,1.5);active.gameplayManaged=true;active.moving=true;active.operatingMode=mode;active.protectionMode=ProtectionMode.BYPASS;trains.put(active.id(),active);
        }
        store.save();store.load();
        for(var restored:trains.values()){
            assert !restored.gameplayManaged&&!restored.moving&&restored.targetSpeed==0&&restored.brakeNotch==7&&restored.protectionMode==ProtectionMode.ACTIVE;
            if(restored.name().endsWith("TR"))assert restored.operatingMode==OperatingMode.TR;
            if(restored.name().endsWith("PT"))assert restored.operatingMode==OperatingMode.PT;
        }
        System.out.println("PASS gameplay provider loss removes cruise demand, hard-stops model and preserves independent emergency/Trip holds");
    }
}
