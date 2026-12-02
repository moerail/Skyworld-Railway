package net.skyworld.sta.api.v8;
import java.util.*;
import java.lang.reflect.*;
import com.google.gson.Gson;

public final class RestartContractTest {
    public static void main(String[] args){
        int[] calls={0};var service=(AutomaticTrainService)Proxy.newProxyInstance(AutomaticTrainService.class.getClassLoader(),new Class<?>[]{AutomaticTrainService.class},(p,m,a)->{
            if(m.getName().equals("restoreAfterRestart")&&a.length==5){calls[0]++;return "RESTORED";}
            if(m.isDefault())return InvocationHandler.invokeDefault(p,m,a);throw new AssertionError(m.getName());
        });
        var packet=AtoProtocol.Packet.RESTART_RESTORE;assert packet.id()==5119&&packet.family()==AtoProtocol.Family.SKY_ATO&&packet.header().NID_MESSAGE()==6508;
        var train=UUID.randomUUID();var ticket=UUID.randomUUID();var owner=UUID.randomUUID();
        assert service.restoreAfterRestart(packet.header(),train,ticket,owner,null,false).equals("RESTORED");
        try{service.restoreAfterRestart(AtoProtocol.Packet.CLAIM.header(),train,ticket,owner,null,false);throw new AssertionError();}catch(IllegalArgumentException expected){}
        assert calls[0]==1;
        var report=new AutomaticTrainService.RestartView(train,ticket,false,null,"READY","",null,1000);
        var gson=new Gson();assert gson.fromJson(gson.toJson(report),AutomaticTrainService.RestartView.class).equals(report);
        assert service.restartCandidates().isEmpty():"An older provider advertises no restore capability";
        System.out.println("PASS private restart Packet5119/Message6508, typed fence, DTO roundtrip and additive provider defaults");
    }
}
