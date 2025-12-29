package com.weather.report.services;

import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import com.weather.report.WeatherReport;
import com.weather.report.model.entities.Measurement;
import com.weather.report.model.entities.Sensor;
import com.weather.report.repositories.CRUDRepository;

/**
 * Service responsible for importing measurements from CSV files and validating
 * them
 * against sensor thresholds, triggering notifications when needed (see README).
 */
public class DataImportingService {

  private DataImportingService(){
    // utility class
  }

  /**
   * Reads measurements from CSV files, persists them through repositories and
   * invokes {@link #checkMeasurement(Measurement)} after each insertion. 
   * The time window format and CSV location are defined in the README.
   *
   * @param filePath path to the CSV file to import
   */
  public static void storeMeasurements(String filePath) {
    CRUDRepository<Measurement, Long> measurementRepository = new CRUDRepository<>(Measurement.class);
    DateTimeFormatter formatter = DateTimeFormatter.ofPattern(WeatherReport.DATE_FORMAT); //defined in WeatherReport
    try(BufferedReader br = new BufferedReader(new FileReader(filePath))) {
      String line = br.readLine(); //skip header
      while((line = br.readLine()) != null) {
        String[] values = line.split(",");
        if (line.isBlank() || values.length != 5) {
          continue; //skip malformed lines
        }
        LocalDateTime timestamp = LocalDateTime.parse(values[0].trim(), formatter);
        String networkCode = values[1].trim();
        String gatewayCode = values[2].trim();
        String sensorCode = values[3].trim();
        double value = Double.parseDouble(values[4].trim());
        Measurement measurement = new Measurement(networkCode, gatewayCode, sensorCode, value, timestamp);
        measurementRepository.create(measurement);
        checkMeasurement(measurement);
      }
    } catch (IOException e) {
      throw new RuntimeException(e);
    }
  }

  /**
   * Validates the saved measurement against the threshold of the corresponding
   * sensor
   * and notifies operators when the value is out of bounds. To be implemented in
   * R1.
   *
   * @param measurement newly stored measurement
   */
  private static void checkMeasurement(Measurement measurement) {
    /***********************************************************************/
    /* Do not change these lines, use currentSensor to check for possible */
    /* threshold violation, tests mocks this db interaction */
    /***********************************************************************/
    CRUDRepository<Sensor, String> sensorRepository = new CRUDRepository<>(Sensor.class);
    Sensor currentSensor = sensorRepository.read().stream()
        .filter(s -> measurement.getSensorCode().equals(s.getCode()))
        .findFirst()
        .orElse(null);
    /***********************************************************************/
  }

}
