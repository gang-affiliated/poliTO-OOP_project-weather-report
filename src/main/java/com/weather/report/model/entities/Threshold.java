package com.weather.report.model.entities;

import com.weather.report.model.ThresholdType;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;

/// A _threshold_ defines an acceptable limit for the values measured by a sensor.
/// 
/// It **always** consists of a numeric value and a 
/// [ThresholdType][com.weather.report.model.ThresholdType] that... system must apply to decide whether a measurement is anomalous.
@Entity
public class Threshold {

  @Id
  @Column(name = "sensor_code")
  private String sensorCode;

  @Column(name = "threshold_value", nullable = false)
  private double value;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false)
  private ThresholdType type;

  @OneToOne(fetch = FetchType.LAZY)
  @MapsId
  @JoinColumn(name = "sensor_code")
  private Sensor sensor;

  public Threshold() {
  }

  public Threshold(ThresholdType type, double value) {
    this.type = type;
    this.value = value;
  }

  public void setValue(double value) {
    this.value = value;
  }

  public void setType(ThresholdType type) {
    this.type = type;
  }

  public void setSensor(Sensor sensor) {
    this.sensor = sensor;
  }

  public Sensor getSensor() {
    return sensor;
  }

  public double getValue() {
    return value;
  }

  public ThresholdType getType() {
    return type;
  }

}
