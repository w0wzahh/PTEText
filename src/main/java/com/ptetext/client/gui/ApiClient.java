package com.ptetext.client.gui;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpRequest.BodyPublishers;
import java.time.Duration;
import java.util.Map;

public class ApiClient {
    static final String BASE = "http://localhost:8080";
    static final HttpClient HTTP = HttpClient.newHttpClient();
    static final ObjectMapper MAPPER = new ObjectMapper();
    private static String sessionId, myName;
    private static int myID;

    public static final class ApiException extends Exception {
        private final int status;
 
        ApiException(int status, String message) {
        super(message);
        this.status = status;
        }
 
        public int status() { return status; }
    }

    private static JsonNode call(String method, String path, Object body) throws Exception{
        HttpRequest.BodyPublisher publisher;
        if (body == null) {
            publisher = BodyPublishers.noBody();
        } else{
            publisher = BodyPublishers.ofString(MAPPER.writeValueAsString(body));
        }
        HttpRequest request = HttpRequest.newBuilder()
                                        .uri(URI.create(BASE + path))
                                        .header("Content-Type", "application/json")
                                        .timeout(Duration.ofSeconds(10))
                                        .method(method,publisher)
                                        .build();

        HttpResponse<String> r = HTTP.send(request, HttpResponse.BodyHandlers.ofString());

        if(r.statusCode() == 401 && sessionId != null){
            sessionId = null;
            myName = null;
            myID = 0;
        }

        if (r.statusCode()/100 != 2) {
            throw new ApiException(r.statusCode(), errorText(r));
        }

        if(r.body().isBlank()){
            return MAPPER.createObjectNode();
        }
        return MAPPER.readTree(r.body());
    }
    
    private static String errorText(HttpResponse<String> r){
        try {
            String msg = MAPPER.readTree(r.body()).path("error").asText();
            
            if (!msg.isEmpty()){
                return msg;
            }
        } catch (Exception ignored){}
        return "HTTP " + r.statusCode();
    }

}
