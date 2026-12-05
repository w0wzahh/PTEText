package com.ptetext.client.gui;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.JTextPane;
import javax.swing.ListSelectionModel;
import javax.swing.Timer;

import com.fasterxml.jackson.databind.JsonNode;

import java.awt.*;
import java.nio.file.Files;

public class MainFrame extends JFrame{
    List<ChatItem> chats = new ArrayList<>();
    JList<String> chatList;
    JTextPane messages;
    JTextField input;
    int currentChat;
    Timer autoRefresh;

    public MainFrame(){
        super("PTEText - " + ApiClient.myName());
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setSize(900, 600);
        setLocationRelativeTo(null);

        JPanel toolbar = new JPanel();
        toolbar.setLayout(new BoxLayout(toolbar, BoxLayout.X_AXIS));

        //new dm button
            JButton newDm = new JButton("New DM");
            newDm.addActionListener(e -> newDirect());
            toolbar.add(newDm);
        
        //new group button
            JButton newGroup = new JButton("New Group");
            newGroup.addActionListener(e -> newGroup());
            toolbar.add(newGroup);

        //change password button
            JButton changePass = new JButton("Change password");
            changePass.addActionListener(e -> changePassword());
            toolbar.add(changePass);

        //refresh button
            JButton refresh = new JButton("Refresh");
            refresh.addActionListener(e -> refreshAll());
            toolbar.add(refresh);

        //edit button
            JButton editMsg = new JButton("Edit msg");
            editMsg.addActionListener(e -> editMessage());
            toolbar.add(editMsg);

        //delete button
            JButton delMsg = new JButton("Delete msg");
            delMsg.addActionListener(e -> deleteMessage());
            toolbar.add(delMsg);

        //contacts button
            JButton contactsButton = new JButton("Contacts");
            contactsButton.addActionListener(e -> new ContactsDialog(this).setVisible(true));
            toolbar.add(contactsButton);

        //attach button
            JButton attach = new JButton("Attach");
            attach.addActionListener(e -> attachFile());
            toolbar.add(attach);

        //download button
            JButton download = new JButton("Download");
            download.addActionListener(e -> downloadFile());
            toolbar.add(download);

        //logout button - pinned to the right end
            toolbar.add(Box.createHorizontalGlue());
            JButton logoutBtn = new JButton("Logout");
            logoutBtn.addActionListener(e -> logout());
            toolbar.add(logoutBtn);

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
        startAutoRefresh();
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
        loadMessages(cid, false);
    }

    private void loadMessages(int cid, boolean quiet){
        try{
            JsonNode msgs = ApiClient.messages(cid);
            StringBuilder sb = new StringBuilder();
            if(msgs.size() == 0){
                sb.append("(no messages yet)");
            }
            for(JsonNode m : msgs){
                String when = m.path("sentAt").asText();
                if(when.length() > 16){ when = when.substring(11,16); }
                sb.append("[").append(m.path("messageId").asLong()).append("] ")
                    .append(when).append("  ")
                    .append(m.path("senderName").asText()).append(": ")
                    .append(m.path("body").asText());
                if(m.hasNonNull("editedAt")){ sb.append(" (edited)"); }
                sb.append("\n");
            }
            String text = sb.toString();
            if(!text.equals(messages.getText())){
                messages.setText(text);
                messages.setCaretPosition(messages.getDocument().getLength());
            }
        }catch(Exception e){
            if(!quiet){
                JOptionPane.showMessageDialog(this, message(e), "Error", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    public void refreshChats(){
        refreshChats(false);
    }

    public void refreshChats(boolean quiet){
        int selectedId = 0;
        int selIdx = chatList.getSelectedIndex();
        if(selIdx >= 0 && selIdx < chats.size()){
            selectedId = chats.get(selIdx).id;
        }
        try{
            chats.clear();
            for(JsonNode c : ApiClient.listChats()){
                chats.add(new ChatItem(
                    c.path("conversationId").asInt(),
                    c.path("label").asText(),
                    c.path("group").asBoolean(),
                    c.path("unreadCount").asInt()));
            }
            DefaultListModel<String> model = new DefaultListModel<>();
            if(chats.isEmpty()){
                model.addElement("No chats yet.");
            }
            for(ChatItem c : chats){
                String entry = esc(c.label) + (c.group ? " (group)" : "")
                        + (c.unread > 0 ? " [" + c.unread + " unread]" : "");
                if(c.unread > 0){
                    entry = "<html><b>" + entry + "</b></html>";
                }
                model.addElement(entry);
            }
            chatList.setModel(model);
            if(selectedId != 0){
                selectChat(selectedId);
            }

        }catch(Exception e){
            if(!quiet){
                JOptionPane.showMessageDialog(this, message(e), "Error", JOptionPane.ERROR_MESSAGE);
            }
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
                if(u.path("userId").asInt() != ApiClient.myId()){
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
            int otherId = users.get(list.getSelectedIndex()).path("userId").asInt();

            int cid = ApiClient.createDirectChat(otherId);
            refreshChats();
            selectChat(cid);

        }catch(Exception e){
            JOptionPane.showMessageDialog(this, message(e), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void newGroup(){
        String title = JOptionPane.showInputDialog(this, "Group title:");
        if(title == null || title.isBlank()){ return; }
        try{
            List<JsonNode> users = new ArrayList<>();
            for(JsonNode u : ApiClient.listUsers()){
                if(u.path("userId").asInt() != ApiClient.myId()){
                    users.add(u);
                }
            }
            if(users.isEmpty()){
                warn("No other users.");
                return;
            }

            String[] names = new String[users.size()];
            for(int i = 0; i < users.size(); i++){
                JsonNode u = users.get(i);
                names[i] = u.path("displayName").asText() + " (@" + u.path("username").asText() + ")";
            }
            JList<String> list = new JList<>(names);

            int result = JOptionPane.showConfirmDialog(this, new JScrollPane(list),
                                                    "Pick members (ctrl-click for several)",
                                                    JOptionPane.OK_CANCEL_OPTION,
                                                    JOptionPane.PLAIN_MESSAGE);
            if(result != JOptionPane.OK_OPTION){ return; }
            int[] picked = list.getSelectedIndices();
            if(picked.length == 0){ return; }
            List<Integer> ids = new ArrayList<>();
            for(int idx : picked){
                ids.add(users.get(idx).path("userId").asInt());
            }

            int cid = ApiClient.createGroupChat(title.trim(), ids);
            refreshChats();
            selectChat(cid);

        }catch(Exception e){
            JOptionPane.showMessageDialog(this, message(e), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void changePassword(){
        JPasswordField current = new JPasswordField(14);
        JPasswordField next = new JPasswordField(14);
        JPanel panel = new JPanel(new GridLayout(2, 2, 6, 6));
        panel.add(new JLabel("Current password:"));
        panel.add(current);
        panel.add(new JLabel("New password:"));
        panel.add(next);

        int result = JOptionPane.showConfirmDialog(this, panel, "Change password",
                                                    JOptionPane.OK_CANCEL_OPTION,
                                                    JOptionPane.PLAIN_MESSAGE);
        if(result != JOptionPane.OK_OPTION){ return; }
        try{
            ApiClient.changePassword(new String(current.getPassword()), new String(next.getPassword()));
            JOptionPane.showMessageDialog(this, "Password changed.", "PTEText",
                                            JOptionPane.INFORMATION_MESSAGE);
        }catch(Exception e){
            JOptionPane.showMessageDialog(this, message(e), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void refreshAll(){
        refreshChats();
        if(currentChat != 0){
            loadMessages(currentChat);
        }
    }

    private void logout(){
        stopAutoRefresh();
        ApiClient.logout();
        dispose();
        new LoginFrame().setVisible(true);
    }

    private void selectChat(int cid){
        for(int i = 0; i < chats.size(); i++){
            if(chats.get(i).id == cid){
                chatList.setSelectedIndex(i);
                break;
            }
        }
    }

    private void startAutoRefresh(){
        autoRefresh = new Timer(3000, e -> {
            if(!isShowing()){
                stopAutoRefresh();
                return;
            }
            refreshChats(true);
            if(currentChat != 0){
                loadMessages(currentChat, true);
            }
            if(!ApiClient.isLoggedIn()){
                sessionExpired();
            }
        });
        autoRefresh.start();
    }

    private void sessionExpired(){
        stopAutoRefresh();
        JOptionPane.showMessageDialog(this, "Session expired - please log in again.",
                                        "PTEText", JOptionPane.WARNING_MESSAGE);
        dispose();
        new LoginFrame().setVisible(true);
    }

    private static String esc(String s){
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private void stopAutoRefresh(){
        if(autoRefresh != null){
            autoRefresh.stop();
        }
    }

    private void warn(String t){
    JOptionPane.showMessageDialog(this, t, "PTEText", JOptionPane.WARNING_MESSAGE);
    }

    //edit-delete
    private void editMessage(){
        if(currentChat == 0){
            warn("Select a chat first."); 
            return;
        }
        String idStr = JOptionPane.showInputDialog(this, "Message ID to edit: ");
        if (idStr == null || idStr.isBlank()) {
            return;
        }
        String body = JOptionPane.showInputDialog(this, "New text: ");
        if (body == null || body.isBlank()) {
            return;
        }
        try {
            ApiClient.editMessage(currentChat, Long.parseLong(idStr.trim()), body);
            loadMessages(currentChat);
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, message(e), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void deleteMessage(){
        if(currentChat == 0){
            warn("Select a chat first.");
            return;
        }
        String idStr = JOptionPane.showInputDialog(this, "Message id to delete:");
        if(idStr == null || idStr.isBlank()){
            return;
        }
        int sure = JOptionPane.showConfirmDialog(this, "Delete message "+idStr.trim()+"?",
                                                "Confirm", JOptionPane.YES_NO_OPTION, 
                                                JOptionPane.WARNING_MESSAGE);
        if (sure != JOptionPane.YES_OPTION) {
            return;
        }
        try {
            ApiClient.deleteMessage(currentChat, Long.parseLong(idStr.trim()));
            loadMessages(currentChat);
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, message(e), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    //attachments
    private void attachFile(){
        if(currentChat == 0){
            warn("Select a chat first.");
            return;
        }
        JFileChooser chooser = new JFileChooser();
        if(chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION){ return; }
        try{
            ApiClient.uploadFile(currentChat, chooser.getSelectedFile());
            loadMessages(currentChat);
            refreshChats();
        }catch(Exception e){
            JOptionPane.showMessageDialog(this, message(e), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void downloadFile(){
        if(currentChat == 0){
            warn("Select a chat first.");
            return;
        }
        JComboBox<ApiClient.FileSearch> by = new JComboBox<>(ApiClient.FileSearch.values());
        JTextField value = new JTextField(20);
        JPanel form = new JPanel(new GridLayout(0, 1));
        form.add(by);
        form.add(value);
        int result = JOptionPane.showConfirmDialog(this, form, "Find file by",
                                                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if(result != JOptionPane.OK_OPTION || value.getText().isBlank()){ return; }

        try{
            ApiClient.DownloadedFile dl = ApiClient.downloadFile(currentChat, by.getItemAt(by.getSelectedIndex()), value.getText().trim());
            JFileChooser chooser = new JFileChooser();
            chooser.setSelectedFile(new File(dl.fileName()));
            if(chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION){ return; }
            Files.write(chooser.getSelectedFile().toPath(), dl.data());
            JOptionPane.showMessageDialog(this, "Saved " + dl.data().length + " bytes.", "PTEText", JOptionPane.INFORMATION_MESSAGE);
        }catch(Exception e){
            JOptionPane.showMessageDialog(this, message(e), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }
}
