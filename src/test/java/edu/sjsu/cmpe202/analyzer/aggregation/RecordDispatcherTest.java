package edu.sjsu.cmpe202.analyzer.aggregation;

import edu.sjsu.cmpe202.analyzer.model.*;
import edu.sjsu.cmpe202.analyzer.output.Report;
import org.junit.jupiter.api.Test;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class RecordDispatcherTest {
    @Test
    void routesEachRecordToItsRegisteredAggregator() {
        RecordDispatcher dispatcher = new RecordDispatcher();
        SensorAggregator sensors = new SensorAggregator();
        DeviceAggregator devices = new DeviceAggregator();
        AccessAggregator access = new AccessAggregator();
        dispatcher.register(SensorReading.class, sensors);
        dispatcher.register(DeviceEvent.class, devices);
        dispatcher.register(AccessRecord.class, access);
        dispatcher.dispatch(new SensorReading("s", 1));
        assertTrue(devices.snapshot().data().isEmpty());
        assertTrue(access.snapshot().data().isEmpty());
        dispatcher.dispatch(new DeviceEvent("d", Severity.INFO));
        dispatcher.dispatch(new AccessRecord("u", "door", AccessResult.GRANTED, 1));
        assertEquals(1, sensors.snapshot().data().size());
        assertTrue(devices.snapshot().data().containsKey("by_device"));
        assertTrue(access.snapshot().data().containsKey("door"));
    }

    @Test
    void duplicateAndMissingRegistrationsAreConfigurationErrors() {
        RecordDispatcher dispatcher = new RecordDispatcher();
        dispatcher.register(SensorReading.class, new SensorAggregator());
        assertThrows(IllegalArgumentException.class,
                () -> dispatcher.register(SensorReading.class, new SensorAggregator()));
        assertThrows(IllegalStateException.class, () -> dispatcher.dispatch(new DeviceEvent("d", Severity.INFO)));
    }

    @Test
    void supportsAdditionalRecordTypesWithoutCategoryBranches() {
        record CustomRecord(String value) implements EventRecord { }
        class CustomAggregator implements Aggregator<CustomRecord> {
            private String value;
            public void accept(CustomRecord record) { value = record.value(); }
            public Report snapshot() { return new Report("custom", Map.of("value", value)); }
        }
        CustomAggregator custom = new CustomAggregator();
        RecordDispatcher dispatcher = new RecordDispatcher();
        dispatcher.register(CustomRecord.class, custom);
        dispatcher.dispatch(new CustomRecord("accepted"));
        assertEquals("accepted", custom.snapshot().data().get("value"));
    }
}
