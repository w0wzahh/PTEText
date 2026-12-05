package com.ptetext.client.gui;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

//import javax.sound.midi.Patch;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ptetext.client.DevServer;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

public class ApiClient {
    //Data fields for the API
        static final String BASE = "http://localhost:8080";
        static final HttpClient HTTP = HttpClient.newHttpClient();
        static final ObjectMapper MAPPER = new ObjectMapper();
        private static String sessionId, myName;
        private static int myId;

    //getters
        public static boolean isLoggedIn(){ return sessionId != null; }
        public static String myName(){ return myName; }
        public static int myId(){ return myId; }

    //HTTP connections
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
            if(body == null){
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

            if(r.statusCode() == 401){
                clearSession();
            }

            if(r.statusCode()/100 != 2){
                throw new ApiException(r.statusCode(), errorText(r));
            }

            if(r.body().isBlank()){
                return MAPPER.createObjectNode();
            }
            return MAPPER.readTree(r.body());
        }

        private static String errorText(HttpResponse<String> r){
            return errorText(r.statusCode(), r.body());
        }
        
        private static String errorText(int status, String body){
            try {
                String msg = MAPPER.readTree(body).path("error").asText();
                
                if(!msg.isEmpty()){
                    return msg;
                }
            } catch (Exception ignored){}
            return "HTTP " + status;
        }

        private static String sid() throws ApiException{
            if(sessionId == null){ throw new ApiException(401, "Session expired - please log in again."); }
            return sessionId;
        }

        private static void clearSession(){
            sessionId = null;
            myName = null;
            myId = 0;
        }

        private static HttpResponse<byte[]> sendRawResponse(HttpRequest request) throws Exception{
            HttpResponse<byte[]> r = HTTP.send(request, HttpResponse.BodyHandlers.ofByteArray());
            if(r.statusCode() == 401){ clearSession(); }
            if(r.statusCode()/100 != 2){
                throw new ApiException(r.statusCode(), errorText(r.statusCode(), new String(r.body(), StandardCharsets.UTF_8)));
            }
            return r;
        }
        
        private static byte[] sendRaw(HttpRequest request) throws Exception{
            return sendRawResponse(request).body();
        }

    //ApiClient methods
        //account methods (user side)
            public static void login(String username, String password) throws Exception{
                JsonNode root = call("POST", "/api/auth/login", Map.of("username",username,"password",password));
                
                //set data
                JsonNode token = root.get("sessionId");
                if(token == null || token.asText().isBlank()){
                    throw new ApiException(500, "Unexpected login response from server.");
                }
                sessionId = token.asText();
                myName = root.path("user").path("displayName").asText();
                myId = root.path("user").path("userId").asInt();
            }

            public static void register(String u, String p, String d) throws Exception{
                call("POST", "/api/auth/register", Map.of("username",u,"password",p,"displayName",d));
            }

            public static void logout(){
                try {
                    call("POST", "/api/auth/logout", Map.of("sessionId",sid()));
                } catch(Exception ignore){}

                clearSession();
            }

            public static void changePassword(String curPass, String newPass) throws Exception{
                call("POST", "/api/auth/change-password", Map.of("sessionId",sid(),"currentPassword",curPass,"newPassword",newPass));
            }

        //JSON nodes return
            public static JsonNode listChats() throws Exception{
                return call("GET", "/api/chat?sessionId="+sid(), null);
            }
            
            public static JsonNode listUsers() throws Exception{
                return call("GET", "/api/users?sessionId="+sid(), null);
            }
        
        //create chats
            public static int createDirectChat(int receiverId) throws Exception{
                JsonNode r = call("POST", "/api/chat/direct", Map.of("sessionId",sid(),"otherUserId",receiverId));
                return r.path("conversationId").asInt();
            }

            public static int createGroupChat(String title, List<Integer>id_list) throws Exception{
                JsonNode r = call("POST", "/api/chat/group", Map.of("sessionId",sid(),"title",title, "memberIds",id_list));
                return r.path("conversationId").asInt();
            }
        
        //message view
            public static JsonNode messages(int chatId) throws Exception{
                return call("GET", "/api/chat/"+chatId+"/messages?sessionId="+sid()+"&limit=50", null);
            }

            public static void sendMessage(int chatId, String msgBody) throws Exception{
                call("POST", "/api/chat/"+chatId+"/messages", Map.of("sessionId",sid(),"body",msgBody));
            }

            public static void markRead(int chatId){
                try {
                    call("POST", "/api/chat/"+chatId+"/read", Map.of("sessionId",sid()));
                } catch (Exception ignore){}
            }

        //edit and delete messages
            public static void editMessage(int cid, long mid, String body) throws Exception{
                call("PATCH", "/api/chat/"+cid+"/messages/"+mid, Map.of("sessionId",sid(),"body",body));
            }
            public static void deleteMessage(int cid, long mid) throws Exception{
                call("DELETE", "/api/chat/"+cid+"/messages/"+mid, Map.of("sessionId",sid()));
            }

        //contacts functions
            public static JsonNode listContacts() throws Exception{
                return call("GET", "/api/contacts?sessionId="+sid(), null);
            }
            public static void addContact(String username, String nickname) throws Exception{
                Map<String,Object> body = new HashMap<>();
                body.put("sessionId", sid());
                body.put("username", username);
                if(nickname != null && !nickname.isBlank()){
                    body.put("nickname", nickname.trim());
                }
                call("POST", "/api/contacts", body);
            }
            public static void removeContact(int userId) throws Exception{
                call("DELETE", "/api/contacts/"+userId+"?sessionId="+sid(), null);
            }

        //attachment methods
            public enum FileSearch{ messageId, attachmentId, fileName }

            //uploader
            public static long uploadFile(int cid, File file) throws Exception{
                String boundary = "----ptetext" + System.nanoTime();
                String name = file.getName().replaceAll("[\"\\r\\n]", "");
                ByteArrayOutputStream body = new ByteArrayOutputStream();
                body.write(("--" + boundary + "\r\n"
                    + "Content-Disposition: form-data; name=\"sessionId\"\r\n\r\n" + sid() + "\r\n"
                    + "--" + boundary + "\r\n"
                    + "Content-Disposition: form-data; name=\"file\"; filename=\"" + name + "\"\r\n"
                    + "Content-Type: application/octet-stream\r\n\r\n").getBytes(StandardCharsets.UTF_8));
                body.write(Files.readAllBytes(file.toPath()));
                body.write(("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));

                HttpRequest request = HttpRequest.newBuilder()
                                                .uri(URI.create(BASE + "/api/attachment/fileUpload/" + cid))
                                                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                                                .timeout(Duration.ofSeconds(30))
                                                .POST(BodyPublishers.ofByteArray(body.toByteArray()))
                                                .build();
                return MAPPER.readTree(sendRaw(request)).get("messageId").asLong();
            }

            //downloader
            public static DownloadedFile downloadFile(int cid, FileSearch by, String input) throws Exception{
                String json = MAPPER.writeValueAsString(Map.of("searchType", by.name(), "input", input, "sessionId", sid()));
                HttpRequest request = HttpRequest.newBuilder()
                                                .uri(URI.create(BASE + "/api/attachment/filedownload/" + cid))
                                                .header("Content-Type", "application/json")
                                                .timeout(Duration.ofSeconds(30))
                                                .POST(BodyPublishers.ofString(json))
                                                .build();
                HttpResponse<byte[]> r = sendRawResponse(request);
                String cd = r.headers().firstValue("Content-Disposition").orElse("");
                String name = "";
                java.util.regex.Matcher star = java.util.regex.Pattern
                    .compile("filename\\*=UTF-8''([^;]+)").matcher(cd);
                java.util.regex.Matcher plain = java.util.regex.Pattern
                    .compile("filename=\"?([^\";]+)\"?").matcher(cd);
                if(star.find()){ name = java.net.URLDecoder.decode(star.group(1), StandardCharsets.UTF_8); }
                else if(plain.find()){ name = plain.group(1); }
                if(name.isBlank()){ name = "download"; }
                return new DownloadedFile(r.body(), name);
            }

            public record DownloadedFile(byte[] data, String fileName) {}

            //deletion. uses attachment ID. need to implement seperately.
            //for now, delete message should work the same with chatId
            public static void deleteFile(long attachmentId) throws Exception{
                call("DELETE", "/api/attachment/fileDeletion/" + attachmentId + "?sessionId=" + sid(), null);
            }
    //main class
        public static void main(String[] args) {
            DevServer.ensureRunning();


            SwingUtilities.invokeLater(() -> {
                try {
                    UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
                } catch (Exception ignored) {}
        
                    new LoginFrame().setVisible(true);
                }
            );
        }


}
