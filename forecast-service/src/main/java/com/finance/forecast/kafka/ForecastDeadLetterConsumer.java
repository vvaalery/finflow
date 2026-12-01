package com.finance.forecast.kafka;

import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.header.Header;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

@Slf4j
@Component
public class ForecastDeadLetterConsumer {

    @KafkaListener(
            topics = {
                    "finflow.transaction-created.forecast.DLT",
                    "finflow.transaction-updated.forecast.DLT",
                    "finflow.transaction-deleted.forecast.DLT",
                    "finflow.transactions-imported.forecast.DLT",
                    "finflow.payment-request-approved.forecast.DLT"
            },
            groupId = "finflow-forecast-dlt-logger"
    )
    public void onDeadLetter(ConsumerRecord<String, String> record) {
        String originalTopic = header(record, "kafka_dlt-original-topic");
        String exceptionMessage = header(record, "kafka_dlt-exception-message");

        log.error(
                "Forecast DLT: событие не обработано. originalTopic={}, dltTopic={}, partition={}, offset={}, key={}, exception={}",
                originalTopic,
                record.topic(),
                record.partition(),
                record.offset(),
                record.key(),
                exceptionMessage
        );
    }

    private String header(ConsumerRecord<String, String> record, String name) {
        Header header = record.headers().lastHeader(name);

        if (header == null) {
            return null;
        }

        return new String(header.value(), StandardCharsets.UTF_8);
    }
}
