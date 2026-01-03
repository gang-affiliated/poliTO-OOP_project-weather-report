package com.weather.report.operations.impl;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import com.weather.report.WeatherReport;
import com.weather.report.exceptions.ElementNotFoundException;
import com.weather.report.exceptions.IdAlreadyInUseException;
import com.weather.report.exceptions.InvalidInputDataException;
import com.weather.report.exceptions.UnauthorizedException;
import com.weather.report.model.ThresholdType;
import com.weather.report.model.UserType;
import com.weather.report.model.entities.Measurement;
import com.weather.report.model.entities.Sensor;
import com.weather.report.model.entities.Threshold;
import com.weather.report.model.entities.User;
import com.weather.report.operations.SensorOperations;
import com.weather.report.reports.Report;
import com.weather.report.reports.SensorReport;
import com.weather.report.repositories.CRUDRepository;
import com.weather.report.repositories.MeasurementRepository;
import com.weather.report.services.AlertingService;

public class SensorOperationsImpl implements SensorOperations {

  private static final Pattern SENSOR_CODE_PATTERN = Pattern.compile("^S_\\d{6}$");
  private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern(WeatherReport.DATE_FORMAT);

  private final CRUDRepository<Sensor, String> sensorRepository = new CRUDRepository<>(Sensor.class);
  private final CRUDRepository<Threshold, String> thresholdRepository = new CRUDRepository<>(Threshold.class);
  private final CRUDRepository<User, String> userRepository = new CRUDRepository<>(User.class);
  private final MeasurementRepository measurementRepository = new MeasurementRepository();

  @Override
  public Sensor createSensor(String code, String name, String description, String username)
      throws IdAlreadyInUseException, InvalidInputDataException, UnauthorizedException {

    ensureMaintainer(username);
    ensureValidSensorCode(code);

    if (sensorRepository.read(code) != null) {
      throw new IdAlreadyInUseException("Sensor with code " + code + " already exists");
    }

    Sensor sensor = new Sensor(code, name, description);
    sensor.setCreatedBy(username);
    sensor.setCreatedAt(LocalDateTime.now());

    return sensorRepository.create(sensor);
  }

  @Override
  public Sensor updateSensor(String code, String name, String description, String username)
      throws InvalidInputDataException, ElementNotFoundException, UnauthorizedException {

    ensureMaintainer(username);
    ensureCodeNotBlank(code);

    Sensor existing = sensorRepository.read(code);
    if (existing == null) {
      throw new ElementNotFoundException("Sensor with code " + code + " not found");
    }

    String originalCreatedBy = existing.getCreatedBy();
    LocalDateTime originalCreatedAt = existing.getCreatedAt();

    existing.setName(name);
    existing.setDescription(description);
    existing.setModifiedBy(username);
    existing.setModifiedAt(LocalDateTime.now());
    
    existing.setCreatedBy(originalCreatedBy);
    existing.setCreatedAt(originalCreatedAt);

    return sensorRepository.update(existing);
  }

  @Override
  public Sensor deleteSensor(String code, String username)
      throws InvalidInputDataException, ElementNotFoundException, UnauthorizedException {

    ensureMaintainer(username);
    ensureCodeNotBlank(code);

    Sensor existing = sensorRepository.read(code);
    if (existing == null) {
      throw new ElementNotFoundException("Sensor with code " + code + " not found");
    }

    Sensor deleted = sensorRepository.delete(code);

    // required by R3
    AlertingService.notifyDeletion(username, code, Sensor.class);

    return deleted;
  }

  @Override
  public Collection<Sensor> getSensors(String... sensorCodes) {
    if (sensorCodes == null || sensorCodes.length == 0) {
      return sensorRepository.read();
    }

    List<Sensor> result = new ArrayList<>();
    for (String code : sensorCodes) {
      if (code == null) {
        continue;
      }
      Sensor sensor = sensorRepository.read(code);
      if (sensor != null) {
        result.add(sensor);
      }
    }
    return result;
  }

  @Override
  public Threshold createThreshold(String sensorCode, ThresholdType type, double value, String username)
      throws InvalidInputDataException, ElementNotFoundException, IdAlreadyInUseException, UnauthorizedException {

    ensureMaintainer(username);
    ensureCodeNotBlank(sensorCode);
    ensureThresholdType(type);

    Sensor sensor = sensorRepository.read(sensorCode);
    if (sensor == null) {
      throw new ElementNotFoundException("Sensor with code " + sensorCode + " not found");
    }

    if (thresholdRepository.read(sensorCode) != null) {
      throw new IdAlreadyInUseException("Threshold already exists for sensor " + sensorCode);
    }

    Threshold threshold = new Threshold(type, value);
    threshold.setSensor(sensor);
    sensor.setThreshold(threshold);

    sensorRepository.update(sensor);

    return thresholdRepository.read(sensorCode);
  }

  @Override
  public Threshold updateThreshold(String sensorCode, ThresholdType type, double value, String username)
      throws InvalidInputDataException, ElementNotFoundException, UnauthorizedException {

    ensureMaintainer(username);
    ensureCodeNotBlank(sensorCode);
    ensureThresholdType(type);

    if (sensorRepository.read(sensorCode) == null) {
      throw new ElementNotFoundException("Sensor with code " + sensorCode + " not found");
    }

    Threshold existing = thresholdRepository.read(sensorCode);
    if (existing == null) {
      throw new ElementNotFoundException("Threshold for sensor " + sensorCode + " not found");
    }

    existing.setType(type);
    existing.setValue(value);

    return thresholdRepository.update(existing);
  }

  @Override
  public SensorReport getSensorReport(String code, String startDate, String endDate)
      throws InvalidInputDataException, ElementNotFoundException {

    ensureCodeNotBlank(code);

    Sensor sensor = sensorRepository.read(code);
    if (sensor == null) {
      throw new ElementNotFoundException("Sensor with code " + code + " not found");
    }

    LocalDateTime start = parseDateOrNull(startDate);
    LocalDateTime end = parseDateOrNull(endDate);

    if (start != null && end != null && start.isAfter(end)) {
      throw new InvalidInputDataException("startDate must be <= endDate");
    }

    List<Measurement> measurements = measurementRepository.readBySensorCodeAndInterval(code, start, end);

    return buildSensorReport(code, startDate, endDate, measurements);
  }

  private void ensureMaintainer(String username) throws UnauthorizedException, InvalidInputDataException {
    ensureUsernameNotBlank(username);

    User user = userRepository.read(username);
    if (user == null) {
      throw new UnauthorizedException("User " + username + " does not exist");
    }
    if (user.getType() != UserType.MAINTAINER) {
      throw new UnauthorizedException("User " + username + " is not authorized");
    }
  }

  private void ensureValidSensorCode(String code) throws InvalidInputDataException {
    ensureCodeNotBlank(code);
    if (!SENSOR_CODE_PATTERN.matcher(code).matches()) {
      throw new InvalidInputDataException("Invalid sensor code format (expected S_######)");
    }
  }

  private void ensureCodeNotBlank(String code) throws InvalidInputDataException {
    if (code == null || code.isBlank()) {
      throw new InvalidInputDataException("Code is mandatory");
    }
  }

  private void ensureUsernameNotBlank(String username) throws InvalidInputDataException {
    if (username == null || username.isBlank()) {
      throw new InvalidInputDataException("Username is mandatory");
    }
  }

  private void ensureThresholdType(ThresholdType type) throws InvalidInputDataException {
    if (type == null) {
      throw new InvalidInputDataException("Threshold type is mandatory");
    }
  }

  private LocalDateTime parseDateOrNull(String date) throws InvalidInputDataException {
    if (date == null) {
      return null;
    }
    try {
      return LocalDateTime.parse(date, DATE_FORMATTER);
    } catch (Exception e) {
      throw new InvalidInputDataException("Invalid date format (expected " + WeatherReport.DATE_FORMAT + ")");
    }
  }

  private SensorReport buildSensorReport(String code, String startDate, String endDate, List<Measurement> measurements) {
    return new SensorReport() {

      @Override
      public String getCode() {
        return code;
      }

      @Override
      public String getStartDate() {
        return startDate;
      }

      @Override
      public String getEndDate() {
        return endDate;
      }

      @Override
      public long getNumberOfMeasurements() {
        return measurements.size();
      }

      @Override
      public double getMean() {
        if (measurements.size() < 2) {
          return 0;
        }
        double sum = 0;
        for (Measurement m : measurements) {
          sum += m.getValue();
        }
        return sum / measurements.size();
      }

      @Override
      public double getVariance() {
        if (measurements.size() < 2) {
          return 0;
        }
        double mean = getMean();
        double sumSq = 0;
        for (Measurement m : measurements) {
          double d = m.getValue() - mean;
          sumSq += d * d;
        }
        return sumSq / (measurements.size() - 1);
      }

      @Override
      public double getStdDev() {
        double var = getVariance();
        return Math.sqrt(var);
      }

      @Override
      public double getMinimumMeasuredValue() {
        if (measurements.isEmpty()) {
          return 0;
        }
        double min = Double.POSITIVE_INFINITY;
        for (Measurement m : measurements) {
          min = Math.min(min, m.getValue());
        }
        return min;
      }

      @Override
      public double getMaximumMeasuredValue() {
        if (measurements.isEmpty()) {
          return 0;
        }
        double max = Double.NEGATIVE_INFINITY;
        for (Measurement m : measurements) {
          max = Math.max(max, m.getValue());
        }
        return max;
      }

      @Override
      public List<Measurement> getOutliers() {
        if (measurements.size() < 2) {
          return List.of();
        }
        double mean = getMean();
        double std = getStdDev();
        double threshold = 2 * std;

        List<Measurement> out = new ArrayList<>();
        for (Measurement m : measurements) {
          if (Math.abs(m.getValue() - mean) >= threshold) {
            out.add(m);
          }
        }
        return out;
      }

      @Override
      public SortedMap<Range<Double>, Long> getHistogram() {
        List<Measurement> outliers = getOutliers();
        List<Measurement> nonOutliers = measurements.stream()
            .filter(m -> !outliers.contains(m))
            .collect(Collectors.toList());

        if (nonOutliers.isEmpty()) {
          return new TreeMap<>((a, b) -> Double.compare(a.getStart(), b.getStart()));
        }

        double min = Double.POSITIVE_INFINITY;
        double max = Double.NEGATIVE_INFINITY;
        for (Measurement m : nonOutliers) {
          min = Math.min(min, m.getValue());
          max = Math.max(max, m.getValue());
        }

        SortedMap<Range<Double>, Long> histogram = new TreeMap<>((a, b) -> Double.compare(a.getStart(), b.getStart()));

        double width = (max - min) / 20.0;

        if (width == 0) {
          Range<Double> only = new DoubleRange(min, max, true);
          histogram.put(only, (long) nonOutliers.size());
          return histogram;
        }

        List<Range<Double>> buckets = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
          double start = min + (i * width);
          double end = (i == 19) ? max : (min + ((i + 1) * width));
          boolean isLast = (i == 19);
          Range<Double> r = new DoubleRange(start, end, isLast);
          buckets.add(r);
          histogram.put(r, 0L);
        }

        for (Measurement m : nonOutliers) {
          double v = m.getValue();
          for (Range<Double> r : buckets) {
            if (r.contains(v)) {
              histogram.put(r, histogram.get(r) + 1);
              break;
            }
          }
        }

        return histogram;
      }

    };
  }

  private static class DoubleRange implements Report.Range<Double> {
    private final double start;
    private final double end;
    private final boolean last;

    DoubleRange(double start, double end, boolean last) {
      this.start = start;
      this.end = end;
      this.last = last;
    }

    @Override
    public Double getStart() {
      return start;
    }

    @Override
    public Double getEnd() {
      return end;
    }

    @Override
    public boolean contains(Double value) {
      if (value == null) {
        return false;
      }
      if (last) {
        return start <= value && value <= end;
      }
      return start <= value && value < end;
    }
  }
}
