package com.mllearning.platform.experiment;

import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

@Component
public class AlgorithmClient {

    private final RestClient client;

    public AlgorithmClient(RestClient.Builder builder, @Value("${ml.service.url}") String serviceUrl) {
        var requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(2));
        requestFactory.setReadTimeout(Duration.ofSeconds(3));
        client = builder.baseUrl(serviceUrl).requestFactory(requestFactory).build();
    }

    public <T> T step(String path, Object request, Class<T> responseType) {
        try {
            T result = client.post()
                    .uri(path)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(request)
                    .retrieve()
                    .body(responseType);

            if (result == null) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "The ML service did not return a result");
            }
            return result;
        } catch (ResourceAccessException exception) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "The ML service is unavailable", exception);
        } catch (RestClientException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "The ML service request failed", exception);
        }
    }
}
