package net.skyworld.sta.api.v8;
import java.util.*;
import com.google.gson.*;
public final class BrakeIntentContractTest {
 public static void main(String[] args){
  var id=UUID.randomUUID();var brake=AutomaticTrainService.Intent.brakeToStop(id,1,2000,"L","","WAIT");
  assert brake.brakeOnly()&&!brake.stopAtTarget()&&brake.cruiseBlocksPerTick()==0&&brake.remainingBlocks()==0;
  brake.header().require(AtoProtocol.Packet.DRIVE_INTENT);
  var gson=new Gson();assert gson.fromJson(gson.toJson(brake),AutomaticTrainService.Intent.class).equals(brake);
  assert !gson.toJsonTree(brake).getAsJsonObject().has("brakeOnly"):"No extra wire flag or packet number";
  assert !new AutomaticTrainService.Intent(id,2,2000,0,0,true,"L","","DOCK").brakeOnly():"Zero-distance precise target remains hard bounded";
  assert !new AutomaticTrainService.Intent(id,3,2000,100,.4,false,"L","","CRUISE").brakeOnly();
  try{AutomaticTrainService.Intent.brakeToStop(id,-1,2000,"L","","WAIT");throw new AssertionError();}catch(IllegalArgumentException expected){}
  System.out.println("PASS explicit brake demand, legacy precise targets/cruise, wire-compatible JSON, packet identity and existing validation");
 }
}
