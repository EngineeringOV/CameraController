package ventures.of.hardware.bms;

import com.pi4j.io.i2c.I2CFactory;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.extern.slf4j.Slf4j;
import ventures.of.controller.MasterController;

import java.io.IOException;

@EqualsAndHashCode(callSuper = true)
@Slf4j
@Data
public class BatteryControllerWaveshareZeroUPSHat extends BatteryControllerWaveshare{

    public BatteryControllerWaveshareZeroUPSHat(MasterController masterController) throws IOException, I2CFactory.UnsupportedBusNumberException {
        super(masterController, 0x43);

        // Register addresses for battery voltage and current
        CONFIG_REGISTER = 0x00;
        SHUNT_VOLTAGE_REGISTER = 0x01;
        BUS_VOLTAGE_REGISTER = 0x02;
        BUS_WATTAGE_REGISTER = 0x03;
        BUS_CURRENT_REGISTER = 0x04;
        CALIBRATION_REGISTER = 0x05;

        CALIBRATION_VALUE = 26868;

        // Prime the cached values, but do not let a missing/unresponsive UPS HAT
        // abort start-up. The reads are retried later from the main loop.
        try {
            lastWattOut = getWattage(device);
            lastAmpOut = getAmperage(device);
            lastBattery = getBattery(device);
        } catch (IOException e) {
            log.warn("Waveshare Zero UPS HAT (0x43) did not respond during init; "
                    + "continuing without initial battery readings: {}", e.getMessage());
        }
    }
}
