package net.skyworld.skyatolite;
import java.util.*;
import java.util.function.LongSupplier;
import net.skyworld.sta.api.v8.AutomaticTrainService;
/** Sample first, then timestamp the check. Never compare a new frame to cycle-start time. */
final class VehicleObservation {
    record Frame(List<AutomaticTrainService.View> views,long checkedAt){
        Frame {views=List.copyOf(views);}
        AutomaticTrainService.View train(UUID id){return views.stream().filter(v->v.train().equals(id)).findFirst().orElse(null);}
    }
    static Frame capture(AutomaticTrainService service){return capture(service,System::currentTimeMillis);}
    static Frame capture(AutomaticTrainService service,LongSupplier clock){var views=List.copyOf(service.trains());return new Frame(views,clock.getAsLong());}
}
