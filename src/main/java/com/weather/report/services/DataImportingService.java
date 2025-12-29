package com.weather.report.services;

import java.io.BufferedReader;
import java.io.FileReader;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Collection;

import com.weather.report.WeatherReport;
import com.weather.report.model.ThresholdType;
import com.weather.report.model.entities.Measurement;
import com.weather.report.model.entities.Network;
import com.weather.report.model.entities.Operator;
import com.weather.report.model.entities.Sensor;
import com.weather.report.model.entities.Threshold;
import com.weather.report.persistence.PersistenceManager;
import com.weather.report.repositories.CRUDRepository;
import com.weather.report.repositories.MeasurementRepository;
import jakarta.persistence.EntityManager;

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
    MeasurementRepository measurementRepository = new MeasurementRepository();
    DateTimeFormatter formatter = DateTimeFormatter.ofPattern(WeatherReport.DATE_FORMAT);

    try (BufferedReader br = new BufferedReader(new FileReader(filePath))) {
      String line = br.readLine(); 
      if (line == null) {
        return; 
      }

      while ((line = br.readLine()) != null) {
        if (line.isBlank()) {
          continue;
        }

        String[] parts = line.split(",");
        if (parts.length < 5) {
          continue; 
        }

        LocalDateTime timestamp = LocalDateTime.parse(parts[0].trim(), formatter);
        String networkCode = parts[1].trim();
        String gatewayCode = parts[2].trim();
        String sensorCode = parts[3].trim();
        double value = Double.parseDouble(parts[4].trim());

        Measurement measurement = new Measurement(networkCode, gatewayCode, sensorCode, value, timestamp);

        measurementRepository.create(measurement);

        checkMeasurement(measurement);
      }
    } catch (Exception e) {
      throw new RuntimeException("Failed to import measurements from: " + filePath, e);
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
    
    // Check if sensor exists and has a threshold
    if (currentSensor == null) {
      return;
    }
    
    Threshold threshold = currentSensor.getThreshold();
    if (threshold == null) {
      return;
    }
    
    // Check if measurement value violates the threshold
    double measurementValue = measurement.getValue();
    double thresholdValue = threshold.getValue();
    ThresholdType thresholdType = threshold.getType();
    
    boolean isViolation = false;
    if (thresholdType == ThresholdType.GREATER_THAN) {
      isViolation = measurementValue > thresholdValue;
    } else if (thresholdType == ThresholdType.LESS_THAN) {
      isViolation = measurementValue < thresholdValue;
    } else if (thresholdType == ThresholdType.GREATER_OR_EQUAL) {
      isViolation = measurementValue >= thresholdValue;
    } else if (thresholdType == ThresholdType.LESS_OR_EQUAL) {
      isViolation = measurementValue <= thresholdValue;
    } else if (thresholdType == ThresholdType.EQUAL) {
      isViolation = measurementValue == thresholdValue;
    } else if (thresholdType == ThresholdType.NOT_EQUAL) {
      isViolation = measurementValue != thresholdValue;
    }
    
    // If violation detected, notify operators
    if (isViolation) {
      // Get the network with operators eagerly loaded using JOIN FETCH
      EntityManager em = PersistenceManager.getEntityManager();
      try {
        Network network = em.createQuery(
            "SELECT n FROM WR_NETWORK n LEFT JOIN FETCH n.operators WHERE n.code = :code",
            Network.class)
            .setParameter("code", measurement.getNetworkCode())
            .getResultStream()
            .findFirst()
            .orElse(null);
        
        if (network != null) {
          Collection<Operator> operators = network.getOperators();
          // Force initialization of operators collection while EM is still open
          if (operators != null && !operators.isEmpty()) {
            // Access operators to ensure they're fully loaded
            operators.size();
            // Create a copy of the operators list to use after EM closes
            Collection<Operator> operatorsCopy = new java.util.ArrayList<>(operators);
            AlertingService.notifyThresholdViolation(operatorsCopy, measurement.getSensorCode());
          }
        }
      } finally {
        em.close();
      }
    }
  }

}
