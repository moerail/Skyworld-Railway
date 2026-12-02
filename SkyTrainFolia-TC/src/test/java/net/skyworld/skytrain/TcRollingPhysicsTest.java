package net.skyworld.skytrain;
import java.util.UUID;
public final class TcRollingPhysicsTest {
    private static TcRollingPhysics.Sample rail(boolean boost,boolean powered,double grade,int bumper){return new TcRollingPhysics.Sample(0,boost,powered,grade,bumper);}
    public static void main(String[] args){
        double coast=TcRollingPhysics.step(.2,rail(false,false,0,0),1,1);assert Math.abs(coast-.1994)<1e-9;
        assert Math.abs(TcRollingPhysics.step(.2,rail(true,true,0,0),1,1)-.26*.997)<1e-9;
        assert Math.abs(TcRollingPhysics.step(.2,rail(true,false,0,0),1,1)-.1*.997)<1e-9;
        assert TcRollingPhysics.step(.029,rail(true,false,0,0),1,1)==0;
        assert TcRollingPhysics.step(0,rail(true,true,0,0),1,1)==0;
        assert TcRollingPhysics.step(0,rail(true,true,0,1),1,1)>0;
        assert TcRollingPhysics.step(0,rail(true,true,0,-1),1,1)<0;
        assert TcRollingPhysics.step(0,rail(true,true,0,2),1,1)==0;
        assert TcRollingPhysics.step(0,rail(false,false,Math.sqrt(.5),0),1,1)<0;
        assert TcRollingPhysics.step(.2,rail(false,false,-Math.sqrt(.5),0),1,1)>.2;
        assert TcRollingPhysics.step(.2,rail(false,false,0,0),0,1)==.2;
        var train=new Train(UUID.randomUUID(),"free",.4,1,1.5);
        train.seedCurrentSpeed(.2);assert train.updateTcRollingSpeed(10,1000,.19)==.19;
        assert train.updateTcRollingSpeed(10,1001,.18)==.19:"One integration per leader tick even after reversal";
        assert train.updateTcRollingSpeed(11,1050,.18)==.18;
        System.out.println("PASS TC coasting/friction, incremental powered boost, unpowered braking, bumper-only rest launch, slope gravity and once-per-tick integration");
    }
}
