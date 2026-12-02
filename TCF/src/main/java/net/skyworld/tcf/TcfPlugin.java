package net.skyworld.tcf;

import java.util.*;
import java.util.concurrent.*;
import org.bukkit.*;
import org.bukkit.block.Sign;
import org.bukkit.block.data.Rail;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.world.*;
import org.bukkit.plugin.java.JavaPlugin;
import net.skyworld.skytrain.GameplayRails;
import net.skyworld.skytrain.api.GameplayEngine;

public final class TcfPlugin extends JavaPlugin implements Listener,CommandExecutor,TabCompleter {
    static final String BASELINE="5.1.12TC.2";
    GameplayEngine engine;
    private ExecutorService compute;
    private NetworkScanner scanner;
    Operations operations;
    private Spawners spawners;
    Messages messages;
    final TurnoutLocks turnouts=new TurnoutLocks();
    private final Set<String> rescans=ConcurrentHashMap.newKeySet();
    private final ConcurrentMap<String,List<String>> routingSigns=new ConcurrentHashMap<>();
    private boolean attached;
    private static final Set<String> ENGINE_COMMANDS=Set.of("scan","connect","create","append","remove","savedtrain","owner","info","tims","drive","cab","hotbar","speedunit","unit","syncstatus");
    @Override public void onEnable(){
        saveDefaultConfig();messages=new Messages(this);
        engine=getServer().getServicesManager().load(GameplayEngine.class);
        if(engine==null||!BASELINE.equals(engine.baseline())){getLogger().severe("TCF baseline mismatch: requires STF "+BASELINE+", found "+(engine==null?"no gameplay API":engine.baseline()));getServer().getPluginManager().disablePlugin(this);return;}
        compute=Executors.newSingleThreadExecutor(r->{var t=new Thread(r,"TCF-planning");t.setDaemon(true);return t;});
        scanner=new NetworkScanner(this,compute);operations=new Operations(this,scanner,compute);spawners=new Spawners(this);
        try{engine.attach(this,operations);attached=true;}catch(IllegalStateException ex){getLogger().severe(ex.getMessage());getServer().getPluginManager().disablePlugin(this);return;}
        Objects.requireNonNull(getCommand("train")).setExecutor(this);getCommand("train").setTabCompleter(this);
        getServer().getPluginManager().registerEvents(this,this);
        Bukkit.getGlobalRegionScheduler().runDelayed(this,task->{for(var world:Bukkit.getWorlds())for(var chunk:world.getLoadedChunks())scanner.scan(world,chunk.getX(),chunk.getZ());},2);
        getLogger().info("TrainCartFolia "+getPluginMeta().getVersion()+" enabled; seven languages including Nederlands. Claim trains with /train claim <train>.");
    }
    @Override public void onDisable(){if(attached){engine.detach(this);attached=false;}if(compute!=null)compute.shutdownNow();}
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true) public void onChunkLoad(ChunkLoadEvent e){if(scanner!=null)scanner.scan(e.getWorld(),e.getChunk().getX(),e.getChunk().getZ());}
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true) public void onChunkUnload(ChunkUnloadEvent e){if(scanner!=null)scanner.unload(e.getWorld(),e.getChunk().getX(),e.getChunk().getZ());}
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true) public void onSign(SignChangeEvent e){
        SignHeader h;try{h=SignHeader.parse(e.getLine(0));}catch(IllegalArgumentException ex){e.setCancelled(true);messages.send(e.getPlayer(),"error",ex.getMessage());return;}
        if(h==null){rescan(e.getBlock());return;}
        if(!e.getPlayer().hasPermission("tcf.build")){e.setCancelled(true);messages.send(e.getPlayer(),"permission");return;}
        String type=Objects.requireNonNullElse(e.getLine(1),"").trim().toLowerCase(Locale.ROOT).split(" ")[0];
        if(h.cart()||!Set.of("station","destination","switcher","tag","property","launch","launcher","announce","eject","spawn","destroy").contains(type)){
            e.setCancelled(true);messages.send(e.getPlayer(),"unsupported",h.cart()?"[cart]":type);return;
        }
        try{var lines=Arrays.stream(e.getLines()).map(line->Objects.requireNonNullElse(line,"")).toList();if(type.equals("station"))StationSpec.parse(lines,10,.4);if(type.equals("spawn"))SpawnSpec.parse(lines);if(type.equals("eject"))EjectSpec.parse(lines,0,-1);
            if(type.equals("launch")||type.equals("launcher"))LaunchSpec.parse(Arrays.stream(e.getLines()).map(line->Objects.requireNonNullElse(line,"")).toList(),.4,0);}
        catch(IllegalArgumentException ex){e.setCancelled(true);messages.send(e.getPlayer(),"error",ex.getMessage());return;}
        rescan(e.getBlock());messages.send(e.getPlayer(),"sign.created",type);
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true) public void onPlace(BlockPlaceEvent e){if(e.getBlock().getBlockData() instanceof Rail||e.getBlock().getState() instanceof Sign)rescan(e.getBlock());}
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true) public void onBreak(BlockBreakEvent e){if(e.getBlock().getBlockData() instanceof Rail||e.getBlock().getState() instanceof Sign)rescan(e.getBlock());}
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true) public void onExplode(BlockExplodeEvent e){for(var b:e.blockList())if(b.getBlockData() instanceof Rail||b.getState() instanceof Sign)rescan(b);}
    private void rescan(org.bukkit.block.Block b){
        var world=b.getWorld();int cx=b.getX()>>4,cz=b.getZ()>>4;String key=world.getName()+":"+cx+":"+cz;
        if(!rescans.add(key))return;
        // Immediately invalidate before the delayed capture, including a rail edited near a waiting train.
        scanner.unload(world,cx,cz);
        Bukkit.getRegionScheduler().runDelayed(this,b.getLocation(),t->{rescans.remove(key);scanner.scan(world,cx,cz);},1);
    }
    void observeSign(GameplayRails.SignView sign,org.bukkit.block.Block rail){if(Operations.type(sign).equals("spawn"))spawners.observe(sign,rail);if(Set.of("destination","switcher","tag","station").contains(Operations.type(sign)))routingSigns.put(sign.key(),sign.lines());}
    void encounterRoutingSign(GameplayRails.SignView sign,org.bukkit.block.Block rail){
        if(rail!=null&&!sign.lines().equals(routingSigns.put(sign.key(),sign.lines())))scanner.scan(rail.getWorld(),rail.getX()>>4,rail.getZ()>>4);
    }
    void refreshRoutingRail(org.bukkit.block.Block rail){scanner.scan(rail.getWorld(),rail.getX()>>4,rail.getZ()>>4);}
    private GameplayEngine.View resolve(String name){return engine.trains().stream().filter(t->t.name().equalsIgnoreCase(name)||t.id().toString().equalsIgnoreCase(name)).findFirst().orElseThrow(()->new IllegalArgumentException("UNKNOWN_TRAIN"));}
    @Override public boolean onCommand(CommandSender sender,Command command,String label,String[] args){
        try{
            if(args.length==0||args[0].equalsIgnoreCase("help")){messages.send(sender,"help");messages.send(sender,"help.property");return true;}
            String action=args[0].toLowerCase(Locale.ROOT);
            if(action.equals("language")||action.equals("lang")){if(args.length!=2||!Messages.LANGUAGES.contains(args[1]))throw new IllegalArgumentException("/train language <"+String.join("|",Messages.LANGUAGES)+">");return forward(sender,new String[]{"language",args[1]});}
            if(ENGINE_COMMANDS.contains(action))return forward(sender,args);
            if(!sender.hasPermission("tcf.admin")){messages.send(sender,"permission");return true;}
            if(action.equals("version")){messages.send(sender,"version",BASELINE,getPluginMeta().getVersion());messages.send(sender,"mode.gameplay");return true;}
            if(action.equals("spawners")){var lines=spawners.statuses();if(lines.isEmpty())messages.send(sender,"spawn.none");else lines.forEach(line->messages.send(sender,"result",line));return true;}
            if(action.equals("reroute")&&args.length==1){
                messages.send(sender,"reroute.started");
                Bukkit.getGlobalRegionScheduler().run(this,task->{var futures=new ArrayList<CompletableFuture<Integer>>();for(var w:Bukkit.getWorlds())for(var chunk:w.getLoadedChunks())futures.add(scanner.scan(w,chunk.getX(),chunk.getZ()));CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new)).whenComplete((v,e)->messages.send(sender,e==null?"scan.done":"error",e==null?futures.stream().mapToInt(CompletableFuture::join).sum():e.getMessage()));});return true;
            }
            if(action.equals("graphscan")){
                if(!(sender instanceof Player p))throw new IllegalArgumentException("PLAYER_REQUIRED");int radius=args.length>1?Integer.parseInt(args[1]):2;Values.finite(radius,0,4);
                var l=p.getLocation();int cx=l.getBlockX()>>4,cz=l.getBlockZ()>>4;var futures=new ArrayList<CompletableFuture<Integer>>();
                for(int x=cx-radius;x<=cx+radius;x++)for(int z=cz-radius;z<=cz+radius;z++)if(l.getWorld().isChunkLoaded(x,z))futures.add(scanner.scan(l.getWorld(),x,z));
                messages.send(sender,"scan.started",futures.size());CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new)).whenComplete((v,e)->{if(e!=null)messages.send(sender,"error",e.getMessage());else messages.send(sender,"scan.done",futures.stream().mapToInt(CompletableFuture::join).sum());});return true;
            }
            if(action.equals("list")){for(var t:engine.trains())messages.send(sender,"train.info",t.name(),t.id(),messages.text(messages.language(sender),"state."+(t.controlled()?operations.status(t.id()):"PHYSICAL_NOT_READY")));return true;}
            if(action.equals("spawn")){
                if(!(sender instanceof Player p)||args.length<2)throw new IllegalArgumentException("/train spawn <name> [members]");
                int members=args.length>2?Integer.parseInt(args[2]):1;var id=engine.spawn(this,args[1],p.getLocation(),p.getLocation().getDirection(),members);
                spawners.prepareSpawned(id,Objects.requireNonNull(GameplayRails.railAt(p.getLocation())));messages.send(sender,"spawn.created",args[1]);return true;
            }
            if(args.length<2)throw new IllegalArgumentException("/train "+action+" <train>");var train=resolve(args[1]);
            if(action.equals("property")){
                var property=PropertyCommand.parse(args);
                if(property.key().equals("mode"))throw new IllegalArgumentException("TCF mode uses /train start and /train stop");
                if(property.key().equals("tag"))return forward(sender,property.query()?new String[]{"tag",train.name(),"list"}:new String[]{"tag",train.name(),property.value().startsWith("-")?"remove":"add",property.value().startsWith("-")?property.value().substring(1):property.value()});
                if(property.key().equals("route")){var forwarded=new ArrayList<String>(List.of("route",train.name(),property.query()?"list":property.value().equals("-")?"clear":"set"));if(!property.query())forwarded.addAll(Arrays.asList(property.value().split("[,;]")));return forward(sender,forwarded.toArray(String[]::new));}
                if(property.query())return forward(sender,new String[]{"property",train.name(),property.engineKey()});
                if(!train.controlled())return forward(sender,new String[]{"property",train.name(),property.engineKey(),property.engineValue()});
                engine.submit(this,train.id(),c->operations.property(c,property.key(),property.value())).whenComplete((r,e)->reply(sender,r,e));return true;
            }
            if(action.equals("destination")&&args.length==2)return forward(sender,new String[]{"property",train.name(),"destination"});
            if(Set.of("tag","route").contains(action)){
                if(action.equals("route")&&(args.length==2||!Set.of("set","add","clear","list").contains(args[2]))){var forwarded=new ArrayList<String>(List.of("route",train.name(),args.length==2?"list":"set"));forwarded.addAll(Arrays.asList(Arrays.copyOfRange(args,2,args.length)));return forward(sender,forwarded.toArray(String[]::new));}
                if(action.equals("tag")&&args.length==2)return forward(sender,new String[]{"tag",train.name(),"list"});
                return forward(sender,args);
            }
            if(!train.controlled()&&action.equals("destination"))return forward(sender,new String[]{"property",train.name(),"destination",String.join(" ",Arrays.copyOfRange(args,2,args.length))});
            if(action.equals("status")){messages.send(sender,"train.info",train.name(),train.id(),messages.text(messages.language(sender),"state."+(train.controlled()?operations.status(train.id()):"PHYSICAL_NOT_READY")));return true;}
            CompletionStage<String> result;
            switch(action){
                case "claim"->result=engine.claim(this,train.id());
                case "release"->result=engine.submit(this,train.id(),c->{if(!turnouts.canReverse(c.id()))throw new IllegalArgumentException("TURNOUT_PASSAGE_NOT_CLEAR");operations.stop(c);}).thenCompose(r->r.equals("APPLIED")?engine.release(this,train.id()):CompletableFuture.completedFuture(r)).thenApply(r->{if(r.equals("RELEASED"))operations.retired(train.id());return r;});
                case "start"->{double speed=args.length>2?Values.speed(args[2]):.4;result=(train.controlled()?CompletableFuture.completedFuture("CLAIMED"):engine.claim(this,train.id())).thenCompose(r->r.equals("CLAIMED")?engine.submit(this,train.id(),c->operations.start(c,speed)):CompletableFuture.completedFuture(r));}
                case "stop"->result=engine.submit(this,train.id(),operations::stop);
                case "destroy"->result=engine.submit(this,train.id(),GameplayEngine.Context::destroy);
                case "reroute"->result=engine.submit(this,train.id(),c->{var s=operations.state(c.id());s.connection=null;s.pending=null;});
                case "destination"->{String dest=args.length>2?String.join(" ",Arrays.copyOfRange(args,2,args.length)):"";result=engine.submit(this,train.id(),c->c.destination(dest.equals("-")?"":dest));}
                case "route"->{var route=Arrays.asList(Arrays.copyOfRange(args,2,args.length));result=engine.submit(this,train.id(),c->c.route(route));}
                case "tag"->{if(args.length!=4||!Set.of("add","remove").contains(args[2]))throw new IllegalArgumentException("/train tag <train> add|remove <tag>");result=engine.submit(this,train.id(),c->c.tag(args[3],args[2].equals("add")));}
                default->{messages.send(sender,"command.unknown",action);return true;}
            }
            result.whenComplete((r,e)->reply(sender,r,e));
        }catch(IllegalArgumentException ex){messages.send(sender,"error",ex.getMessage());}return true;
    }
    private boolean forward(CommandSender sender,String[] args){return Bukkit.dispatchCommand(sender,"st "+String.join(" ",args));}
    private void reply(CommandSender sender,String result,Throwable error){messages.send(sender,error==null?"result":"error",error==null?messages.text(messages.language(sender),"result."+result):error.getMessage());}
    @Override public List<String> onTabComplete(CommandSender sender,Command command,String alias,String[] args){
        if(args.length>1&&ENGINE_COMMANDS.contains(args[0].toLowerCase(Locale.ROOT))){var st=Bukkit.getPluginCommand("st");if(st!=null)return st.tabComplete(sender,"train",args);}
        List<String> choices=args.length==1?List.of("help","version","list","scan","graphscan","reroute","spawn","spawners","destroy","claim","release","start","stop","destination","route","tag","property","status","language","info","tims","connect","create","append","remove","savedtrain","owner","drive","cab","hotbar","syncstatus"):
            args.length==2?(args[0].equalsIgnoreCase("language")?Messages.LANGUAGES:engine.trains().stream().map(GameplayEngine.View::name).toList()):args.length==3&&args[0].equalsIgnoreCase("tag")?List.of("add","remove","list"):args.length==3&&args[0].equalsIgnoreCase("property")?List.of("speed","speedlimit","maxspeed","destination","tag","route","playersenter","playersexit","sound","invincible","pushable"):List.of();
        String prefix=args[args.length-1].toLowerCase(Locale.ROOT);return choices.stream().filter(s->s.toLowerCase(Locale.ROOT).startsWith(prefix)).sorted().toList();
    }
}
