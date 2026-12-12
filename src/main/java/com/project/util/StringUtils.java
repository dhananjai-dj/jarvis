package com.project.util;

import com.project.dao.entities.Conversation;

import java.util.List;
import java.util.StringJoiner;

public class StringUtils {
    public static String parseConversationListToString(List<Conversation> conversationList) {
        StringJoiner stringJoiner = new StringJoiner(",");
        for (Conversation conversation : conversationList) {
            stringJoiner.add(
                    "{" +
                            "Role:" + conversation.getRole() +
                            ",Message:" + conversation.getMessage() +
                            ",Time:" + conversation.getCreationTime()
                            + "}"
            );
        }
        return stringJoiner.toString();
    }

    public static boolean isNotEmpty(String str) {
        return str != null && !str.isBlank();
    }

    public static boolean isEmpty(String str) {
        return str == null || str.isBlank();
    }

    public static int parseInt(String number) {
        try {
            return Integer.parseInt(number);
        } catch (Exception e) {

        }
        return 0;
    }

    public static double parseDouble(String number) {
        try {
            return Double.parseDouble(number);
        } catch (Exception e) {
        }
        return 0d;
    }

    public static boolean isEqual(String... args) {
        if (args == null || args.length < 2) {
            return true;
        }
        String first = args[0];
        for (int i = 1; i < args.length; i++) {
            String current = args[i];
            if (first == null ? current != null : !first.equalsIgnoreCase(current)) {
                return false;
            }
        }
        return true;
    }

}
