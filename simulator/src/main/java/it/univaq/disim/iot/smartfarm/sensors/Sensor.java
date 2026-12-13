package it.univaq.disim.iot.smartfarm.sensors;



/** Sensore che produce una misura numerica a ogni chiamata. */
public interface Sensor{
    /**
     * Esegue una lettura nell'unità dichiarata dall'anagrafica del sensore.
     *
     * @return valore della misura
     */
    double read();
}
