package tv.lumo.api.generated.model;

import java.net.URI;
import java.util.Objects;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonCreator;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.lang.Nullable;
import java.time.OffsetDateTime;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;


import java.util.*;
import jakarta.annotation.Generated;

/**
 * TermsAcceptanceStatus
 */

@Generated(value = "org.openapitools.codegen.languages.SpringCodegen", comments = "Generator version: 7.14.0")
public class TermsAcceptanceStatus {

  private Boolean acceptanceRequired;

  private @Nullable UUID currentVersionId = null;

  private @Nullable Integer currentVersion = null;

  private @Nullable Integer acceptedVersion = null;

  @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
  private @Nullable OffsetDateTime acceptedAt = null;

  public TermsAcceptanceStatus() {
    super();
  }

  /**
   * Constructor with only required parameters
   */
  public TermsAcceptanceStatus(Boolean acceptanceRequired) {
    this.acceptanceRequired = acceptanceRequired;
  }

  public TermsAcceptanceStatus acceptanceRequired(Boolean acceptanceRequired) {
    this.acceptanceRequired = acceptanceRequired;
    return this;
  }

  /**
   * True when terms are in force and the account either never accepted any version, or last accepted one older than the latest version published with `requires_acceptance`. 
   * @return acceptanceRequired
   */
  @NotNull 
  @JsonProperty("acceptance_required")
  public Boolean getAcceptanceRequired() {
    return acceptanceRequired;
  }

  public void setAcceptanceRequired(Boolean acceptanceRequired) {
    this.acceptanceRequired = acceptanceRequired;
  }

  public TermsAcceptanceStatus currentVersionId(@Nullable UUID currentVersionId) {
    this.currentVersionId = currentVersionId;
    return this;
  }

  /**
   * The version in force. Null while no terms have been published.
   * @return currentVersionId
   */
  @Valid 
  @JsonProperty("current_version_id")
  public @Nullable UUID getCurrentVersionId() {
    return currentVersionId;
  }

  public void setCurrentVersionId(@Nullable UUID currentVersionId) {
    this.currentVersionId = currentVersionId;
  }

  public TermsAcceptanceStatus currentVersion(@Nullable Integer currentVersion) {
    this.currentVersion = currentVersion;
    return this;
  }

  /**
   * Get currentVersion
   * @return currentVersion
   */
  
  @JsonProperty("current_version")
  public @Nullable Integer getCurrentVersion() {
    return currentVersion;
  }

  public void setCurrentVersion(@Nullable Integer currentVersion) {
    this.currentVersion = currentVersion;
  }

  public TermsAcceptanceStatus acceptedVersion(@Nullable Integer acceptedVersion) {
    this.acceptedVersion = acceptedVersion;
    return this;
  }

  /**
   * The most recent version this account accepted, if any.
   * @return acceptedVersion
   */
  
  @JsonProperty("accepted_version")
  public @Nullable Integer getAcceptedVersion() {
    return acceptedVersion;
  }

  public void setAcceptedVersion(@Nullable Integer acceptedVersion) {
    this.acceptedVersion = acceptedVersion;
  }

  public TermsAcceptanceStatus acceptedAt(@Nullable OffsetDateTime acceptedAt) {
    this.acceptedAt = acceptedAt;
    return this;
  }

  /**
   * When it accepted `accepted_version`.
   * @return acceptedAt
   */
  @Valid 
  @JsonProperty("accepted_at")
  public @Nullable OffsetDateTime getAcceptedAt() {
    return acceptedAt;
  }

  public void setAcceptedAt(@Nullable OffsetDateTime acceptedAt) {
    this.acceptedAt = acceptedAt;
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (o == null || getClass() != o.getClass()) {
      return false;
    }
    TermsAcceptanceStatus termsAcceptanceStatus = (TermsAcceptanceStatus) o;
    return Objects.equals(this.acceptanceRequired, termsAcceptanceStatus.acceptanceRequired) &&
        Objects.equals(this.currentVersionId, termsAcceptanceStatus.currentVersionId) &&
        Objects.equals(this.currentVersion, termsAcceptanceStatus.currentVersion) &&
        Objects.equals(this.acceptedVersion, termsAcceptanceStatus.acceptedVersion) &&
        Objects.equals(this.acceptedAt, termsAcceptanceStatus.acceptedAt);
  }

  @Override
  public int hashCode() {
    return Objects.hash(acceptanceRequired, currentVersionId, currentVersion, acceptedVersion, acceptedAt);
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder();
    sb.append("class TermsAcceptanceStatus {\n");
    sb.append("    acceptanceRequired: ").append(toIndentedString(acceptanceRequired)).append("\n");
    sb.append("    currentVersionId: ").append(toIndentedString(currentVersionId)).append("\n");
    sb.append("    currentVersion: ").append(toIndentedString(currentVersion)).append("\n");
    sb.append("    acceptedVersion: ").append(toIndentedString(acceptedVersion)).append("\n");
    sb.append("    acceptedAt: ").append(toIndentedString(acceptedAt)).append("\n");
    sb.append("}");
    return sb.toString();
  }

  /**
   * Convert the given object to string with each line indented by 4 spaces
   * (except the first line).
   */
  private String toIndentedString(Object o) {
    if (o == null) {
      return "null";
    }
    return o.toString().replace("\n", "\n    ");
  }
}

