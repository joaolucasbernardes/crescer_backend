package br.com.crescer.backend.guardian;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serializable;

/**
 * Endereço do responsável, modelado como value object (alinhado ao FHIR Address). Todos os campos
 * são opcionais (minimização LGPD): a clínica coleta o que conseguir para localizar a família.
 */
@Embeddable
public class Address implements Serializable {

  @Column(name = "postal_code", length = 8)
  private String postalCode;

  @Column(length = 160)
  private String street;

  @Column(length = 20)
  private String number;

  @Column(length = 100)
  private String complement;

  @Column(length = 100)
  private String neighborhood;

  @Column(length = 100)
  private String city;

  @Column(length = 2)
  private String state;

  protected Address() {
    // exigido pelo JPA
  }

  public Address(
      String postalCode,
      String street,
      String number,
      String complement,
      String neighborhood,
      String city,
      String state) {
    this.postalCode = postalCode;
    this.street = street;
    this.number = number;
    this.complement = complement;
    this.neighborhood = neighborhood;
    this.city = city;
    this.state = state;
  }

  public String getPostalCode() {
    return postalCode;
  }

  public String getStreet() {
    return street;
  }

  public String getNumber() {
    return number;
  }

  public String getComplement() {
    return complement;
  }

  public String getNeighborhood() {
    return neighborhood;
  }

  public String getCity() {
    return city;
  }

  public String getState() {
    return state;
  }
}
