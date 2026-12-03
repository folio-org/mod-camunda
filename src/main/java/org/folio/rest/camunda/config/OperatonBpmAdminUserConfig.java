package org.folio.rest.camunda.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Provide access to Operaton's admin settings.
 */
@Component
@ConfigurationProperties("operaton.bpm.admin-user")
public class OperatonBpmAdminUserConfig {

  private String email;

  private String firstName;

  private String id;

  private String lastName;

  private String password;

  /**
   * Get the e-mail.
   *
   * @return The value.
   */
  public String getEmail() {
    return email;
  }

  /**
   * Get the first name.
   *
   * @return The value.
   */
  public String getFirstName() {
    return firstName;
  }

  /**
   * Get the ID.
   *
   * @return The value.
   */
  public String getId() {
    return id;
  }

  /**
   * Get the last name.
   *
   * @return The value.
   */
  public String getLastName() {
    return lastName;
  }

  /**
   * Get the pass word.
   *
   * @return The value.
   */
  public String getPassword() {
    return password;
  }

  /**
   * Set the e-mail.
   *
   * @param email The value.
   */
  public void setEmail(String email) {
    this.email = email;
  }

  /**
   * Set the first name.
   *
   * @param firstName The value.
   */
  public void setFirstName(String firstName) {
    this.firstName = firstName;
  }

  /**
   * Set the id.
   *
   * @param id The value.
   */
  public void setId(String id) {
    this.id = id;
  }

  /**
   * Set the last name.
   *
   * @param lastName The value.
   */
  public void setLastName(String lastName) {
    this.lastName = lastName;
  }

  /**
   * Set the pass word.
   *
   * @param password The value.
   */
  public void setPassword(String password) {
    this.password = password;
  }

}
