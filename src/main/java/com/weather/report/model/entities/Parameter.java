package com.weather.report.model.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

/// A _parameter_ is a value associated with the gateway it belongs to.
/// 
/// It allows storing state or configuration information.
@Entity
public class Parameter {

  public static final String EXPECTED_MEAN_CODE = "EXPECTED_MEAN";
  public static final String EXPECTED_STD_DEV_CODE = "EXPECTED_STD_DEV";
  public static final String BATTERY_CHARGE_PERCENTAGE_CODE = "BATTERY_CHARGE";

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  private String code;
  private String name;
  private String description;

  
  @Column(name = "param_value")
  private double value;

  @ManyToOne(fetch = FetchType.EAGER)
  @JoinColumn(name = "gateway_code", nullable = false)
  private Gateway gateway;

  public Parameter() {
  }

  public Parameter(Gateway gateway, String code, String name, String description, double value) {
    this.gateway = gateway;
    this.code = code;
    this.name = name;
    this.description = description;
    this.value = value;
  }

  public Gateway getGateway() {
    return gateway;
  }

  public String getCode() {
    return code;
  }

  public String getName() {
    return name;
  }

  public String getDescription() {
    return description;
  }

  public double getValue() {
    return value;
  }

  public void setName(String name) {
    this.name = name;
  }

  public void setDescription(String description) {
    this.description = description;
  }

  public void setValue(double value) {
    this.value = value;
  }
}
