package com.ptetext.client.gui;

import java.awt.BorderLayout;
import java.awt.FlowLayout;

import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;

import com.fasterxml.jackson.databind.JsonNode;

public class ContactsDialog extends JDialog{
    DefaultListModel<Contact> model = new DefaultListModel<>();
    JList<Contact> list = new JList<>(model);
    
    public ContactsDialog(JFrame owner){
        super(owner, "Contacts", true);

        //add contact
        JButton addButton = new JButton("Add");
        addButton.addActionListener(e -> addContact());

        //delete contact
        JButton removeButton = new JButton("Remove");
        removeButton.setEnabled(false);
        removeButton.addActionListener(e -> removeContact());

        //close button
        JButton closeButton = new JButton("Close");
        closeButton.addActionListener(e -> dispose());

        //contact list
        list.addListSelectionListener(e -> removeButton.setEnabled(!list.isSelectionEmpty()));

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT));
        buttons.add(addButton);
        buttons.add(removeButton);
        buttons.add(closeButton);

        add(new JScrollPane(list),BorderLayout.CENTER);
        add(buttons, BorderLayout.SOUTH);
        setSize(420,360);
        setLocationRelativeTo(owner);
        refresh();
    }

    private void addContact(){
        String username = JOptionPane.showInputDialog(this, "Add Username:");
        if (username == null || username.isBlank()) {
            return;
        }
        String nickname = JOptionPane.showInputDialog(this, "Set a Nickname (optional):");
        try {
            ApiClient.addContact(username.trim(), nickname);
            refresh();
        } catch (Exception e) {
            errorHandler(e);
        }
    }
    private void removeContact(){
        try {
            ApiClient.removeContact(list.getSelectedValue().userId());
            refresh();
        } catch (Exception e) {
            errorHandler(e);
        }
    }
    private void refresh(){
        try {
            model.clear();
            for(JsonNode c : ApiClient.listContacts()){
                model.addElement(new Contact(c.get("userId").asInt(), label(c)));
            }
        } catch (Exception e) {
            errorHandler(e);
        }
    }

    private static String label(JsonNode c){
        String nick = c.path("nickname").asText("");
        return c.path("displayName").asText() + " (@" + c.path("username").asText() + ")"
            + (nick.isEmpty() ? "" : " - " + nick)
            + (c.path("favorite").asBoolean() ? " *" : "");
    }

    private void errorHandler(Exception e) {
        JOptionPane.showMessageDialog(this, message(e), "Error", 
                                    JOptionPane.ERROR_MESSAGE);
    }

    private static String message(Exception e){
        return e instanceof ApiClient.ApiException ? e.getMessage()
                : e.getMessage() == null ? e.toString() : e.getMessage();
    }

    record Contact(int userId,String label){
        @Override
        public String toString(){
            return label;
        }
    }
}
