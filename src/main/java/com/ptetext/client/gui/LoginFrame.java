package com.ptetext.client.gui;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import java.awt.*;

public final class LoginFrame extends JFrame{
    JTextField username, displayName;
    JPasswordField password;
    JLabel status;

    public LoginFrame(){
        super("PTEText - Log in");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setResizable(false);

        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));

        username = new JTextField(16);
        password = new JPasswordField(16);
        displayName = new JTextField(16);
        status = new JLabel(" ");

        panel.add(row("Username:", username));
        panel.add(Box.createVerticalStrut(8));
        panel.add(row("Password:", password));
        panel.add(Box.createVerticalStrut(8));
        panel.add(row("Display name (register only):", displayName));
        panel.add(Box.createVerticalStrut(12));

        JPanel buttons = new JPanel();
        JButton login = new JButton("Log in");
        JButton register = new JButton("Register");
        login.addActionListener(e -> doLogin());
        register.addActionListener(e -> doRegister());
        buttons.add(login);
        buttons.add(register);
        panel.add(buttons);
 
        status.setForeground(new Color(180,0,0));
        panel.add(Box.createVerticalStrut(8));
        panel.add(status);
 
        setContentPane(panel);
        pack();
        setLocationRelativeTo(null);
    }

    private static JPanel row(String label, JComponent field){
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT));
        p.add(new JLabel(label));
        p.add(field);
        return p;
    }

    private void doLogin(){
        status.setForeground(new Color(180,0,0));
        status.setText(" ");
        String u = username.getText().trim();
        String p = new String(password.getPassword());
        if(u.isEmpty() || p.isEmpty()){
            status.setText("Enter username and password.");
            return;
        }
        try{
            ApiClient.login(u,p);
        }catch(Exception e){
            status.setText("Login failed: "+message(e));
            return;
        }
        dispose();
        new MainFrame().setVisible(true);
    }

    private void doRegister(){
        status.setForeground(new Color(180,0,0));
        status.setText(" ");
        String u = username.getText().trim();
        String p = new String(password.getPassword());
        String d = displayName.getText().trim();
        if(u.isEmpty() || p.isEmpty() || d.isEmpty()){
            status.setText("Fill in all three fields to register.");
            return;
        }
        try{
            ApiClient.register(u,p,d);
            status.setText("Registered! Now log in.");
            status.setForeground(new Color(0,120,0));
        }catch(Exception e){
            status.setText("Register failed: "+message(e));
        }
    }
 
    private static String message(Exception e){
        return e instanceof ApiClient.ApiException ? e.getMessage()
                : e.getMessage() == null ? e.toString() : e.getMessage();
    }
}
