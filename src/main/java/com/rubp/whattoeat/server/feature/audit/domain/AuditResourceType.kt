package com.rubp.whattoeat.server.feature.audit.domain

import com.fasterxml.jackson.annotation.JsonProperty

enum class AuditResourceType {
    @JsonProperty("stall") STALL,
    @JsonProperty("stall_category") STALL_CATEGORY,
    @JsonProperty("dish") DISH,
    @JsonProperty("image") IMAGE,
    @JsonProperty("rating") RATING,
    @JsonProperty("account") ACCOUNT,
    @JsonProperty("invitation") INVITATION,
    @JsonProperty("campus") CAMPUS,
    @JsonProperty("building") BUILDING,
    @JsonProperty("location") LOCATION
}
