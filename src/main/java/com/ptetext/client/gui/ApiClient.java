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
            try {
                String msg = MAPPER.readTree(r.body()).path("error").asText();
                
                if(!msg.isEmpty()){
                    return msg;
                }
            } catch (Exception ignored){}
            return "HTTP " + r.statusCode();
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
