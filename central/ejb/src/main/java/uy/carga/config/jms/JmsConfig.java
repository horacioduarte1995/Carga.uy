package uy.carga.config.jms;

import jakarta.jms.JMSDestinationDefinition;

@JMSDestinationDefinition(
        name = "java:jboss/exported/jms/queue/eventPositionQueue",
        interfaceName = "jakarta.jms.Queue",
        destinationName = "eventPositionQueue"
)
public class JmsConfig {
}
