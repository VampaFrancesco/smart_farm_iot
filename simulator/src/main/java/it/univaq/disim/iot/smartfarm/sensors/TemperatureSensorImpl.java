package it.univaq.disim.iot.smartfarm.sensors;

import java.util.concurrent.ThreadLocalRandom;

public class TemperatureSensorImpl implements Sensor {
    @Override
    public double read() {
        return ThreadLocalRandom.current().nextDouble(18.0, 30.0);
    }
}