package tv.lumo.api.generated.model;

import java.net.URI;
import java.util.Objects;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonCreator;
import org.springframework.lang.Nullable;
import java.time.OffsetDateTime;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;


import java.util.*;
import jakarta.annotation.Generated;

/**
 * PublishLegalDraftRequest
 */

@Generated(value = "org.openapitools.codegen.languages.SpringCodegen", comments = "Generator version: 7.14.0")
public class PublishLegalDraftRequest {

  private Boolean requiresAcceptance = false;

  public PublishLegalDraftRequest requiresAcceptance(Boolean requiresAcceptance) {
    this.requiresAcceptance = requiresAcceptance;
    return this;
  }

  /**
   * Ask accounts to accept this version of the terms of use. Leave it off for a correction, a reformulation or a change of company details. 
   * @return requiresAcceptance
   */
  
  @JsonProperty("requires_acceptance")
  public Boolean getRequiresAcceptance() {
    return requiresAcceptance;
  }

  public void setRequiresAcceptance(Boolean requiresAcceptance) {
    this.requiresAcceptance = requiresAcceptance;
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (o == null || getClass() != o.getClass()) {
      return false;
    }
    PublishLegalDraftRequest publishLegalDraftRequest = (PublishLegalDraftRequest) o;
    return Objects.equals(this.requiresAcceptance, publishLegalDraftRequest.requiresAcceptance);
  }

  @Override
  public int hashCode() {
    return Objects.hash(requiresAcceptance);
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder();
    sb.append("class PublishLegalDraftRequest {\n");
    sb.append("    requiresAcceptance: ").append(toIndentedString(requiresAcceptance)).append("\n");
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

