package com.palacios_chacana.tcgstore.module.compras.client;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.util.concurrent.TimeUnit;

/**
 * Cliente de mensajería del módulo compras: es la única clase que habla con Kafka.
 * CompraService le entrega el evento ya armado (JSON) y este lo publica en el tópico "compras".
 * Misma idea que InformeClient con SNS.
 */
@Component
public class CompraClient {

    private static final Logger log = LoggerFactory.getLogger(CompraClient.class);
    private static final long TIMEOUT_SECONDS = 10;

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final String topic;

    public CompraClient(KafkaTemplate<String, String> kafkaTemplate,
                        @Value("${app.kafka.topic-compras:compras}") String topic) {
        this.kafkaTemplate = kafkaTemplate;
        this.topic = topic;
    }

    /**
     * Publica el evento con key = id de la compra (todos los eventos de una compra caen en la misma
     * partición y se procesan en orden). Espera la confirmación del broker antes de responder al front.
     * Devuelve "partición/offset" para el log.
     */
    public String publicar(String key, String eventoJson) {
        try {
            SendResult<String, String> result = kafkaTemplate.send(topic, key, eventoJson)
                    .get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
            return result.getRecordMetadata().partition() + "/" + result.getRecordMetadata().offset();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw noDisponible(e);
        } catch (Exception e) {
            // ExecutionException, TimeoutException o KafkaException (broker caído, tópico inexistente...)
            throw noDisponible(e);
        }
    }

    private ResponseStatusException noDisponible(Exception e) {
        // El detalle va al log; al cliente solo le llega un mensaje genérico.
        log.error("Error publicando en Kafka (tópico {})", topic, e);
        return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "No se pudo enviar la compra a procesamiento. Intenta de nuevo en unos segundos.");
    }
}
