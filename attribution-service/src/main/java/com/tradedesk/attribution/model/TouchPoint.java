package com.tradedesk.attribution.model;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.springframework.data.neo4j.core.schema.GeneratedValue;
import org.springframework.data.neo4j.core.schema.Id;
import org.springframework.data.neo4j.core.schema.Node;
import org.springframework.data.neo4j.core.schema.Relationship;

import java.time.Instant;

/**
 * Touch Point - Represents a single interaction in the customer journey
 * Stored in Neo4j graph database for efficient path traversal
 */
@Node
@Data
@SuperBuilder
@NoArgsConstructor
public class TouchPoint {

    @Id
    @GeneratedValue
    private Long id;

    private String eventId;
    private String userId;
    private String campaignId;
    private String creativeId;
    private String channel; // display, video, social, search, email
    private String eventType; // impression, click, view
    private Instant timestamp;
    private Double attributionWeight;
    private String deviceType;
    private String geo;

    @Relationship(type = "NEXT", direction = Relationship.Direction.OUTGOING)
    private TouchPoint nextTouchPoint;

    @Relationship(type = "CONVERTS_TO", direction = Relationship.Direction.OUTGOING)
    private Conversion conversion;
}
