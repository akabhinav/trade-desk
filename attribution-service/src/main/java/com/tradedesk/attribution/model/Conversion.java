package com.tradedesk.attribution.model;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.springframework.data.neo4j.core.schema.GeneratedValue;
import org.springframework.data.neo4j.core.schema.Id;
import org.springframework.data.neo4j.core.schema.Node;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Conversion node in attribution graph
 */
@Node
@Data
@SuperBuilder
@NoArgsConstructor
public class Conversion {

    @Id
    @GeneratedValue
    private Long id;

    private String conversionId;
    private String userId;
    private String conversionType;
    private BigDecimal value;
    private String currency;
    private Instant timestamp;
    private String orderId;
}
