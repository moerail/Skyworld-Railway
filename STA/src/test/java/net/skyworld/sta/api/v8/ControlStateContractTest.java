package net.skyworld.sta.api.v8;
import java.util.*;
import com.google.gson.Gson;
public final class ControlStateContractTest {
    public static void main(String[] args){
        var state=new AutomaticTrainService.ControlState(UUID.randomUUID(),true,false,true,null,1000);
        assert new Gson().fromJson(new Gson().toJson(state),AutomaticTrainService.ControlState.class).equals(state);
        AutomaticTrainService old=(AutomaticTrainService)java.lang.reflect.Proxy.newProxyInstance(ControlStateContractTest.class.getClassLoader(),new Class[]{AutomaticTrainService.class},(p,m,a)->{
            if(m.isDefault())return java.lang.reflect.InvocationHandler.invokeDefault(p,m,a);throw new AssertionError(m.getName());});
        assert old.controlState(state.train())==null:"Old providers are unknown, never proof of an orphan";
        System.out.println("PASS additive control provenance JSON and safe unknown-state default");
    }
}
