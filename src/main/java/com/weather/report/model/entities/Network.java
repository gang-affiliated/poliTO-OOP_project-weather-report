package com.weather.report.model.entities;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToMany;

import java.util.Collection;

import com.weather.report.model.Timestamped;


/// A _monitoring network_ that represents a logical set of system elements.
/// 
/// It may have a list of _operators_ responsible for receiving notifications.
@Entity(name = "WR_NETWORK")
public class Network extends Timestamped {

  @Id
  private String code;

  
  private String name;
  private String description;
  @ManyToMany //many to many relationship with operators
  private Collection<Operator> operators;
  @ManyToMany //many to many relationship with gateways
  private Collection<Gateway> gateways;

  public Network() {
    // default constructor
  }

  public Network(String code, String name, String description) {
    this.code = code;
    this.name = name;
    this.description = description;
  }

  public Collection<Operator> getOperators() {
    return operators;
  }

  public void setOperators(Collection<Operator> operators) {
    this.operators = operators;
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

  public void addOperator(Operator operator) {
    if (this.operators == null) {
      this.operators = new java.util.ArrayList<>();
    }
    boolean alreadyExists = this.operators.stream()
        .anyMatch(op -> op.getEmail().equals(operator.getEmail()));
    if (!alreadyExists) {
      this.operators.add(operator);
    }
  }

  public Collection<Gateway> getGateways() {
    return gateways;
  }

  public void setGateways(Collection<Gateway> gateways) {
    this.gateways = gateways;
  }

  public void addGateway(Gateway gateway) {
    if (this.gateways == null) {
      this.gateways = new java.util.ArrayList<>();
    }
    boolean alreadyExists = this.gateways.stream()
        .anyMatch(gw -> gw.getCode().equals(gateway.getCode()));
    if (!alreadyExists) {
      this.gateways.add(gateway);
    }
  }

  public void removeGateway(Gateway gateway) {
    if (this.gateways != null) {
      this.gateways.remove(gateway);
    }
  }
}
