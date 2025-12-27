package com.weather.report.model.entities;

import java.util.ArrayList;
import java.util.Collection;

import com.weather.report.model.Timestamped;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;

/// A _gateway_ groups multiple devices that monitor the same physical quantity.  
/// 
/// It can be configured through parameters that provide information about its state or values needed for interpreting the measurements.
@Entity
public class Gateway extends Timestamped {

  @Id
  private String code;

  private String name;
  private String description;

  @OneToMany(mappedBy = "gateway", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
  private Collection<Parameter> parameters = new ArrayList<>();

  public Gateway() {
  }

  public Gateway(String code, String name, String description) {
    this.code = code;
    this.name = name;
    this.description = description;
  }

  public Collection<Parameter> getParameters() {
    return parameters;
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

  public void setName(String name) {
    this.name = name;
  }

  public void setDescription(String description) {
    this.description = description;
  }
}
