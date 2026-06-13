package jcode.agent;

public record ConversationTurn(
    String content,
    long durationMs
) {}
