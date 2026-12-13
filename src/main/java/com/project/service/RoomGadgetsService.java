package com.project.service;

import com.project.dto.requests.LightActionRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;

@Service
public class RoomGadgetsService {

    private static final String BROADCAST_IP = "192.168.1.255";
    private static final Integer BULB_PORT = 38899;
    private static final Logger logger = LoggerFactory.getLogger(RoomGadgetsService.class);
    private final ObjectMapper objectMapper;

    public RoomGadgetsService(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }


    public String setColor(String toolInput) {
        try {
            LightActionRequest lightActionRequest = objectMapper.convertValue(toolInput, LightActionRequest.class);
            return sendCommand(lightActionRequest.toCommandJson());
        } catch (Exception e) {
            logger.error("Error in setting color {}", e.getMessage());
        }
        return objectMapper.writeValueAsString(Map.of("status", "failure", "message", "Some Error occurred"));
    }

    private String sendCommand(String command) {
        String message;
        String status = "failure";
        logger.info("Command {}", command);
        try {
            try (DatagramSocket datagramSocket = new DatagramSocket()) {
                datagramSocket.setSoTimeout(3000);
                datagramSocket.setBroadcast(true);
                byte[] data = command.getBytes(StandardCharsets.UTF_8);
                InetAddress address = InetAddress.getByName(BROADCAST_IP);
                datagramSocket.send(new DatagramPacket(data, data.length, address, BULB_PORT));

                DatagramPacket reply = new DatagramPacket(new byte[1024], 1024);
                datagramSocket.receive(reply);
                message = new String(reply.getData(), 0, reply.getLength(), StandardCharsets.UTF_8);
                status = "success";
            }
        } catch (Exception e) {
            logger.error("Error in sending command to the bulb {}", e.getMessage());
            message = e.getMessage();
        }
        return objectMapper.writeValueAsString(Map.of("status", status, "message", message));

    }

}
