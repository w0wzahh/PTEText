package com.ptetext.client.gui;

import java.util.ArrayList;
import java.util.List;

import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.JTextPane;
import javax.swing.ListSelectionModel;

import com.fasterxml.jackson.databind.JsonNode;

import java.awt.*;

public class MainFrame extends JFrame{
    List<ChatItem> chats = new ArrayList<>();
    JList<String> chatList;
    JTextPane messages;
    JTextField input;
    int currentChat;

    public MainFrame(){
        super("PTEText - " + ApiClient.myName());
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setSize(900, 600);
        setLocationRelativeTo(null);

        JPanel toolbar = new JPanel(new FlowLayout(FlowLayout.LEFT));

        //new dm button
            JButton newDm = new JButton("New DM");
            newDm.addActionListener(e -> newDirect());
            toolbar.add(newDm);
        
        //new group button
            toolbar.add(new JButton("New Group"));
        
        //change password button
            toolbar.add(new JButton("Change password"));

        //refresh button
            toolbar.add(new JButton("Refresh"));

        //logout button
            toolbar.add(new JButton("Logout"));

        chatList = new JList<>();
        JScrollPane chatScroll = new JScrollPane(chatList);
        chatScroll.setPreferredSize(new Dimension(220,0));

        messages = new JTextPane();
        messages.setEditable(false);
        messages.setFont(new Font("Monospaced", Font.PLAIN, 13));
        JScrollPane msgScroll = new JScrollPane(messages);
        
        JPanel inputPanel = new JPanel(new BorderLayout());
        input = new JTextField();
        JButton send = new JButton("Send");
        inputPanel.add(input, BorderLayout.CENTER);
        inputPanel.add(send, BorderLayout.EAST);
        send.addActionListener(e -> send());

        JPanel center = new JPanel(new BorderLayout());
        center.add(msgScroll, BorderLayout.CENTER);
        center.add(inputPanel, BorderLayout.SOUTH);
 
        JPanel root = new JPanel(new BorderLayout());
        root.add(toolbar, BorderLayout.NORTH);
        root.add(chatScroll, BorderLayout.WEST);
        root.add(center, BorderLayout.CENTER);
 
        setContentPane(root);

        wireEvents();
        refreshChats();
    }

    private void wireEvents(){
        chatList.addListSelectionListener(e -> {
                if(e.getValueIsAdjusting()){ return; }
                int idx = chatList.getSelectedIndex();
                if(idx < 0 || idx >= chats.size()){ return; }
                ChatItem c = chats.get(idx);
                if(c.id == currentChat){ return; }
                currentChat = c.id;
                loadMessages(currentChat);    
                ApiClient.markRead(currentChat);
            }
        );
 
        input.addActionListener(e -> send());
    }

    private void loadMessages(int cid){
        try{
            JsonNode msgs = ApiClient.messages(cid);
            StringBuilder sb = new StringBuilder();
            if(msgs.size() == 0){
                sb.append("(no messages yet)");
            }
            for(JsonNode m : msgs){
                String when = m.get("sentAt").asText();
                if(when.length() > 16){ when = when.substring(11,16); }
                sb.append(when).append("  ")
                  .append(m.get("senderName").asText()).append(": ")
                  .append(m.get("body").asText());
                if(m.hasNonNull("editedAt")){ sb.append(" (edited)"); }
                sb.append("\n");
            }
            messages.setText(sb.toString());
            messages.setCaretPosition(messages.getDocument().getLength());
        }catch(Exception e){
            JOptionPane.showMessageDialog(this, message(e), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    public void refreshChats(){
        try{
            chats.clear();
            for(JsonNode c : ApiClient.listChats()){
                chats.add(new ChatItem(
                    c.get("conversationId").asInt(),
                    c.get("label").asText(),
                    c.get("group").asBoolean(),
                    c.get("unreadCount").asInt()));
            }
            DefaultListModel<String> model = new DefaultListModel<>();
            for(ChatItem c : chats){
                model.addElement(c.label + (c.group ? " (group)" : "")
                        + (c.unread > 0 ? " [" + c.unread + " unread]" : ""));
            }
            chatList.setModel(model);

        }catch(Exception e){
                JOptionPane.showMessageDialog(this, message(e), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    //sending logic
    private void send(){
        String text = input.getText().trim();
        if(text.isEmpty() || currentChat == 0){ return; }
        try{
            ApiClient.sendMessage(currentChat, text);
            input.setText("");
            loadMessages(currentChat);
            refreshChats();
        }catch(Exception e){
            JOptionPane.showMessageDialog(this, message(e), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private static String message(Exception e){
        return e instanceof ApiClient.ApiException ? e.getMessage()
                : e.getMessage() == null ? e.toString() : e.getMessage();
    }

    record ChatItem(int id, String label, boolean group, int unread){}

    //toolbar buttons
    private void newDirect(){
        try{
            List<JsonNode>users = new ArrayList<>();
            for(JsonNode u : ApiClient.listUsers()){
                if(u.get("userId").asInt() != ApiClient.myId()){
                    users.add(u);
                }
            }
            if (users.isEmpty()){
                warn("No other users.");
                return;
            }

            //picker
            String[] names = new String[users.size()];
            for(int i = 0; i < users.size(); i++){
                JsonNode u = users.get(i);
                names[i] = u.path("displayName").asText() + " (@" + u.path("username").asText() + ")";
            }
            JList<String> list = new JList<>(names);
            list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);

            int result = JOptionPane.showConfirmDialog(this, new JScrollPane(list),
                                                    "Choose a user", JOptionPane.OK_CANCEL_OPTION,
                                                    JOptionPane.PLAIN_MESSAGE);
            if(result != JOptionPane.OK_OPTION){ return; }
            if(list.getSelectedIndex() < 0){ return; }
            int otherId = users.get(list.getSelectedIndex()).get("userId").asInt();

            int cid = ApiClient.createDirectChat(otherId);
            refreshChats();
            for(int i = 0; i < chats.size(); i++){
                
                if(chats.get(i).id == cid){
                    chatList.setSelectedIndex(i);
                    break;
                }
            }

        }catch(Exception e){
            JOptionPane.showMessageDialog(this, message(e), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }
    private void warn(String t){
    JOptionPane.showMessageDialog(this, t, "PTEText", JOptionPane.WARNING_MESSAGE);
    }        
}
