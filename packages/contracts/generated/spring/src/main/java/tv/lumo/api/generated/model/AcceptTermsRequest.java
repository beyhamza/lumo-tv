package tv.lumo.api.generated.model;

import java.net.URI;
import java.util.Objects;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonCreator;
import java.util.UUID;
import org.springframework.lang.Nullable;
import java.time.OffsetDateTime;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;


import java.util.*;
import jakarta.annotation.Generated;

/**
 * AcceptTermsRequest
 */

@Generated(value = "org.openapitools.codegen.languages.SpringCodegen", comments = "Generator version: 7.14.0")
public class AcceptTermsRequest {

  private UUID versionId;

  public AcceptTermsRequest() {
    super();
  }

  /**
   * Constructor with only required parameters
   */
  public AcceptTermsRequest(UUID versionId) {
    this.versionId = versionId;
  }

  public AcceptTermsRequest versionId(UUID versionId) {
    this.versionId = versionId;
    return this;
  }

  /**
   * The version the user read, as `GET /me/terms-acceptance` gave it.
   * @return versionId
   */
  @NotNull @Valid 
  @JsonProperty("version_id")
  public UUID getVersionId() {
    return versionId;
  }

  public void setVersionId(UUID versionId) {
    this.versionId = versionId;
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (o == null || getClass() != o.getClass()) {
      return false;
    }
    AcceptTermsRequest acceptTermsRequest = (AcceptTermsRequest) o;
    return Objects.equals(this.versionId, acceptTermsRequest.versionId);
  }

  @Override
  public int hashCode() {
    return Objects.hash(versionId);
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder();
    sb.append("class AcceptTermsRequest {\n");
    sb.append("    versionId: ").append(toIndentedString(versionId)).append("\n");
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

