package com.eventqr.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public class QrCheckinPayload {

    @JsonProperty("ticket_id")
    @JsonAlias({"ticketId"})
    private Long ticketId;

    @JsonProperty("event_id")
    @JsonAlias({"eventId"})
    private Long eventId;

    @JsonProperty("user_id")
    @JsonAlias({"userId"})
    private Long userId;

    @JsonProperty("registered_at")
    @JsonAlias({"registeredAt"})
    private String registeredAt;

    private String nonce;

    private String sig;

    public Long getTicketId() { return ticketId; }
    public void setTicketId(Long ticketId) { this.ticketId = ticketId; }

    public Long getEventId() { return eventId; }
    public void setEventId(Long eventId) { this.eventId = eventId; }

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }

    public String getRegisteredAt() { return registeredAt; }
    public void setRegisteredAt(String registeredAt) { this.registeredAt = registeredAt; }

    public String getNonce() { return nonce; }
    public void setNonce(String nonce) { this.nonce = nonce; }

    public String getSig() { return sig; }
    public void setSig(String sig) { this.sig = sig; }
}
