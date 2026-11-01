package tv.lumo.api.generated.model;

import java.net.URI;
import java.util.Objects;
import com.fasterxml.jackson.annotation.JsonValue;
import java.time.OffsetDateTime;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;


import java.util.*;
import jakarta.annotation.Generated;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * Every stable error code this API emits, ingestion codes included.  Grouped by concern:  - **Generic** — `VALIDATION_FAILED`, `UNAUTHENTICATED`,   `ACCESS_TOKEN_EXPIRED`, `FORBIDDEN`, `NOT_FOUND`, `CONFLICT`,   `RATE_LIMITED`, `INTERNAL_ERROR`. - **Account and sign-in** — `EMAIL_ALREADY_REGISTERED`,   `INVALID_CREDENTIALS`, `PASSWORD_TOO_WEAK`, `OAUTH_TOKEN_INVALID`,   `VERIFICATION_TOKEN_INVALID`, `VERIFICATION_TOKEN_EXPIRED`,   `RESET_TOKEN_INVALID`, `RESET_TOKEN_EXPIRED`.   `REGISTRATION_CLOSED`, a `403` when an administrator has closed the   creation of new accounts. Existing accounts are not affected. - **Legal documents** — `LEGAL_DOCUMENT_NOT_PUBLISHED`,   `LEGAL_VERSION_NOT_FOUND`, `LEGAL_DRAFT_ALREADY_EXISTS`,   `LEGAL_VERSION_NOT_DRAFT`, `LEGAL_VERSION_INCOMPLETE`,   `LEGAL_VERSION_NOT_CURRENT`, `LEGAL_ACCEPTANCE_NOT_APPLICABLE`. - **Sessions** — `REFRESH_TOKEN_INVALID`, `REFRESH_TOKEN_REUSED`,   `DEVICE_NOT_FOUND`. - **TV activation (RFC 8628)** — `AUTHORIZATION_PENDING`, `SLOW_DOWN`,   `ACCESS_DENIED`, `EXPIRED_TOKEN`, `DEVICE_CODE_NOT_FOUND`,   `DEVICE_CODE_EXPIRED`, `DEVICE_CODE_ALREADY_USED`. - **Sources and ingestion** — `SOURCE_NOT_FOUND`, `SOURCE_NOT_READY`,   `SOURCE_SYNC_IN_PROGRESS`, `SOURCE_SYNC_RATE_LIMITED`, plus every   `IngestionErrorCode`. - **Catalogue and user data** — `CHANNEL_NOT_FOUND`,   `VOD_ITEM_NOT_FOUND`, `SERIES_NOT_FOUND`, `EPISODE_NOT_FOUND`,   `FAVORITE_NOT_FOUND`, `FAVORITE_ALREADY_EXISTS`,   `FAVORITE_GROUP_NOT_FOUND`, `FAVORITE_GROUP_ALREADY_EXISTS`,   `FAVORITE_GROUP_NOT_DELETABLE`, `WATCHLIST_ITEM_NOT_FOUND`,   `IDEMPOTENCY_KEY_REUSED`.    The last one is only ever the default group. It is separate from a   bare `CONFLICT` for the same reason as the quota codes below: a client   that cannot tell \"this one in particular cannot go\" from \"something   clashed\" has nothing useful to say to the person holding the remote. - **Programme guide** — `EPG_WINDOW_TOO_LARGE`, a `422` from   `GET /sources/{id}/epg` when the batch over the window exceeds one of   its two ceilings. Its own code rather than `VALIDATION_FAILED`   because the request was well-formed and the fix is different: not   \"correct the parameters\" but \"ask for less at a time\". - **Plan limits and billing** — `SOURCE_LIMIT_REACHED`,   `DEVICE_LIMIT_REACHED`, `ALREADY_SUBSCRIBED`,   `BILLING_CUSTOMER_NOT_FOUND`.    The first two exist so that hitting a quota is never reported as a   bare `CONFLICT`. A client that cannot tell \"you already have this\" from   \"your plan stops here\" cannot offer the one thing that resolves the   second: removing something, or upgrading. 
 */

@Generated(value = "org.openapitools.codegen.languages.SpringCodegen", comments = "Generator version: 7.14.0")
public enum ErrorCode {
  
  VALIDATION_FAILED("VALIDATION_FAILED"),
  
  UNAUTHENTICATED("UNAUTHENTICATED"),
  
  ACCESS_TOKEN_EXPIRED("ACCESS_TOKEN_EXPIRED"),
  
  FORBIDDEN("FORBIDDEN"),
  
  NOT_FOUND("NOT_FOUND"),
  
  CONFLICT("CONFLICT"),
  
  RATE_LIMITED("RATE_LIMITED"),
  
  INTERNAL_ERROR("INTERNAL_ERROR"),
  
  EMAIL_ALREADY_REGISTERED("EMAIL_ALREADY_REGISTERED"),
  
  INVALID_CREDENTIALS("INVALID_CREDENTIALS"),
  
  PASSWORD_TOO_WEAK("PASSWORD_TOO_WEAK"),
  
  OAUTH_TOKEN_INVALID("OAUTH_TOKEN_INVALID"),
  
  VERIFICATION_TOKEN_INVALID("VERIFICATION_TOKEN_INVALID"),
  
  VERIFICATION_TOKEN_EXPIRED("VERIFICATION_TOKEN_EXPIRED"),
  
  RESET_TOKEN_INVALID("RESET_TOKEN_INVALID"),
  
  RESET_TOKEN_EXPIRED("RESET_TOKEN_EXPIRED"),
  
  REFRESH_TOKEN_INVALID("REFRESH_TOKEN_INVALID"),
  
  REFRESH_TOKEN_REUSED("REFRESH_TOKEN_REUSED"),
  
  DEVICE_NOT_FOUND("DEVICE_NOT_FOUND"),
  
  AUTHORIZATION_PENDING("AUTHORIZATION_PENDING"),
  
  SLOW_DOWN("SLOW_DOWN"),
  
  ACCESS_DENIED("ACCESS_DENIED"),
  
  EXPIRED_TOKEN("EXPIRED_TOKEN"),
  
  DEVICE_CODE_NOT_FOUND("DEVICE_CODE_NOT_FOUND"),
  
  DEVICE_CODE_EXPIRED("DEVICE_CODE_EXPIRED"),
  
  DEVICE_CODE_ALREADY_USED("DEVICE_CODE_ALREADY_USED"),
  
  SOURCE_NOT_FOUND("SOURCE_NOT_FOUND"),
  
  SOURCE_NOT_READY("SOURCE_NOT_READY"),
  
  SOURCE_SYNC_IN_PROGRESS("SOURCE_SYNC_IN_PROGRESS"),
  
  SOURCE_SYNC_RATE_LIMITED("SOURCE_SYNC_RATE_LIMITED"),
  
  SOURCE_UNREACHABLE("SOURCE_UNREACHABLE"),
  
  SOURCE_AUTH_FAILED("SOURCE_AUTH_FAILED"),
  
  SOURCE_EXPIRED("SOURCE_EXPIRED"),
  
  SOURCE_MAX_CONNECTIONS("SOURCE_MAX_CONNECTIONS"),
  
  SOURCE_INVALID_FORMAT("SOURCE_INVALID_FORMAT"),
  
  SOURCE_EMPTY("SOURCE_EMPTY"),
  
  SOURCE_TOO_LARGE("SOURCE_TOO_LARGE"),
  
  CHANNEL_NOT_FOUND("CHANNEL_NOT_FOUND"),
  
  VOD_ITEM_NOT_FOUND("VOD_ITEM_NOT_FOUND"),
  
  SERIES_NOT_FOUND("SERIES_NOT_FOUND"),
  
  EPISODE_NOT_FOUND("EPISODE_NOT_FOUND"),
  
  FAVORITE_NOT_FOUND("FAVORITE_NOT_FOUND"),
  
  FAVORITE_ALREADY_EXISTS("FAVORITE_ALREADY_EXISTS"),
  
  FAVORITE_GROUP_NOT_FOUND("FAVORITE_GROUP_NOT_FOUND"),
  
  FAVORITE_GROUP_ALREADY_EXISTS("FAVORITE_GROUP_ALREADY_EXISTS"),
  
  FAVORITE_GROUP_NOT_DELETABLE("FAVORITE_GROUP_NOT_DELETABLE"),
  
  WATCHLIST_ITEM_NOT_FOUND("WATCHLIST_ITEM_NOT_FOUND"),
  
  IDEMPOTENCY_KEY_REUSED("IDEMPOTENCY_KEY_REUSED"),
  
  EPG_WINDOW_TOO_LARGE("EPG_WINDOW_TOO_LARGE"),
  
  SOURCE_LIMIT_REACHED("SOURCE_LIMIT_REACHED"),
  
  DEVICE_LIMIT_REACHED("DEVICE_LIMIT_REACHED"),
  
  ALREADY_SUBSCRIBED("ALREADY_SUBSCRIBED"),
  
  BILLING_CUSTOMER_NOT_FOUND("BILLING_CUSTOMER_NOT_FOUND"),
  
  REGISTRATION_CLOSED("REGISTRATION_CLOSED"),
  
  LEGAL_DOCUMENT_NOT_PUBLISHED("LEGAL_DOCUMENT_NOT_PUBLISHED"),
  
  LEGAL_VERSION_NOT_FOUND("LEGAL_VERSION_NOT_FOUND"),
  
  LEGAL_DRAFT_ALREADY_EXISTS("LEGAL_DRAFT_ALREADY_EXISTS"),
  
  LEGAL_VERSION_NOT_DRAFT("LEGAL_VERSION_NOT_DRAFT"),
  
  LEGAL_VERSION_INCOMPLETE("LEGAL_VERSION_INCOMPLETE"),
  
  LEGAL_VERSION_NOT_CURRENT("LEGAL_VERSION_NOT_CURRENT"),
  
  LEGAL_ACCEPTANCE_NOT_APPLICABLE("LEGAL_ACCEPTANCE_NOT_APPLICABLE");

  private final String value;

  ErrorCode(String value) {
    this.value = value;
  }

  @JsonValue
  public String getValue() {
    return value;
  }

  @Override
  public String toString() {
    return String.valueOf(value);
  }

  @JsonCreator
  public static ErrorCode fromValue(String value) {
    for (ErrorCode b : ErrorCode.values()) {
      if (b.value.equals(value)) {
        return b;
      }
    }
    throw new IllegalArgumentException("Unexpected value '" + value + "'");
  }
}

