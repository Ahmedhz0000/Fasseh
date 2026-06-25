package com.transcription.services;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.transcription.models.Meeting;
import com.transcription.models.Summary;
import com.transcription.models.TranscriptLine;
import com.transcription.repositories.MeetingRepository;
import com.transcription.repositories.SummaryRepository;
import com.transcription.repositories.TranscriptLineRepository;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Service that handles AI-powered summary generation.
 * Connects to a local Ollama service, with a smart keyword-based fallback if Ollama is offline.
 */
@Slf4j
@Service
public class SummaryService {

    private final SummaryRepository summaryRepository;
    private final TranscriptLineRepository transcriptLineRepository;
    private final MeetingRepository meetingRepository;
    private final ObjectMapper objectMapper;
    private final RestTemplate restTemplate;

    @Value("${app.ollama.url:http://localhost:11434}")
    private String ollamaUrl;

    @Value("${app.ollama.model:llama3}")
    private String ollamaModel;

    public SummaryService(SummaryRepository summaryRepository,
                          TranscriptLineRepository transcriptLineRepository,
                          MeetingRepository meetingRepository) {
        this.summaryRepository = summaryRepository;
        this.transcriptLineRepository = transcriptLineRepository;
        this.meetingRepository = meetingRepository;
        this.objectMapper = new ObjectMapper();
        this.restTemplate = new RestTemplate();
    }

    /**
     * Retrieves the summary for a given meeting.
     */
    @Transactional(readOnly = true)
    public Optional<Summary> getSummaryByMeetingId(Long meetingId) {
        return summaryRepository.findByMeetingId(meetingId);
    }

    /**
     * Compiles the meeting transcript, generates a summary using Ollama or fallback, and saves it.
     */
    @Transactional
    public Summary generateSummaryForMeeting(Long meetingId) {
        log.info("Starting summary generation for meeting ID: {}", meetingId);
        
        Meeting meeting = meetingRepository.findById(meetingId)
                .orElseThrow(() -> new IllegalArgumentException("Meeting not found: " + meetingId));

        List<TranscriptLine> lines = transcriptLineRepository.findByMeetingIdOrderByTimestampAsc(meetingId);

        if (lines.isEmpty()) {
            log.info("No transcript lines found for meeting ID: {}. Generating empty summary.", meetingId);
            Summary emptySummary = Summary.builder()
                    .meeting(meeting)
                    .summaryText("No speech was detected during this meeting session. A summary could not be generated.")
                    .keyDecisions("• No decisions were recorded.")
                    .actionItems("• No action items were recorded.")
                    .risks("• No risks were identified.")
                    .nextSteps("• No next steps were established.")
                    .generatedAt(Instant.now())
                    .build();
            return summaryRepository.save(emptySummary);
        }

        // Concatenate transcript lines
        String fullTranscript = lines.stream()
                .map(line -> String.format("%s: %s", 
                        line.getSpeaker() != null ? line.getSpeaker() : "Speaker", 
                        line.getText()))
                .collect(Collectors.joining("\n"));

        // Try generating with Ollama
        try {
            return generateWithOllama(meeting, fullTranscript);
        } catch (Exception e) {
            log.warn("Ollama summarization failed (url: {}, model: {}). Error: {}. Falling back to keyword-based simulator.", 
                    ollamaUrl, ollamaModel, e.getMessage());
            return generateFallbackSummary(meeting, lines);
        }
    }

    private Summary generateWithOllama(Meeting meeting, String transcript) throws Exception {
        String prompt = "You are an expert meeting assistant. Below is the transcript of a meeting session:\n" +
                "-----------------------------------\n" +
                transcript + "\n" +
                "-----------------------------------\n" +
                "Please analyze the transcript and generate a detailed meeting summary, decisions list, action items, risks, and next steps.\n" +
                "Your response MUST be in JSON format matching the following keys:\n" +
                "{\n" +
                "  \"summary\": \"A concise paragraph summarizing the meeting discussions, key topics, and overall outcome.\",\n" +
                "  \"decisions\": \"A bulleted list of key decisions made during the meeting (use • characters for bullets).\",\n" +
                "  \"action_items\": \"A bulleted list of action items, specifying who is responsible for what (use • characters for bullets).\",\n" +
                "  \"risks\": \"A bulleted list of potential risks, blockages, or concerns mentioned or implied (use • characters for bullets).\",\n" +
                "  \"next_steps\": \"A bulleted list of immediate next steps for the team (use • characters for bullets).\"\n" +
                "}\n" +
                "Do not include any other text, markdown formatting, or preamble outside the JSON object. Return ONLY the JSON object.";

        String requestUrl = ollamaUrl + "/api/generate";

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);

        Map<String, Object> requestBody = new HashMap<>();
        requestBody.put("model", ollamaModel);
        requestBody.put("prompt", prompt);
        requestBody.put("stream", false);
        requestBody.put("format", "json");

        HttpEntity<Map<String, Object>> requestEntity = new HttpEntity<>(requestBody, headers);

        log.debug("Sending request to Ollama: {}", requestUrl);
        String responseStr = restTemplate.postForObject(requestUrl, requestEntity, String.class);
        log.debug("Ollama raw response: {}", responseStr);

        OllamaResponse responseObj = objectMapper.readValue(responseStr, OllamaResponse.class);
        String innerJsonText = responseObj.getResponse();

        // Extract JSON block if surrounded by markdown code blocks
        innerJsonText = sanitizeJsonString(innerJsonText);

        InnerSummaryJson parsedSummary = objectMapper.readValue(innerJsonText, InnerSummaryJson.class);

        Summary summary = Summary.builder()
                .meeting(meeting)
                .summaryText(extractText(parsedSummary.getSummary()).replace("• ", "")) // summary shouldn't have bullets usually
                .keyDecisions(extractText(parsedSummary.getDecisions()))
                .actionItems(extractText(parsedSummary.getAction_items()))
                .risks(extractText(parsedSummary.getRisks()))
                .nextSteps(extractText(parsedSummary.getNext_steps()))
                .generatedAt(Instant.now())
                .build();

        return summaryRepository.save(summary);
    }

    private String extractText(com.fasterxml.jackson.databind.JsonNode node) {
        if (node == null || node.isNull()) return "";
        if (node.isArray()) {
            java.util.List<String> items = new java.util.ArrayList<>();
            for (com.fasterxml.jackson.databind.JsonNode n : node) {
                String text = n.asText().trim();
                if (!text.startsWith("•") && !text.startsWith("-")) {
                    text = "• " + text;
                }
                items.add(text);
            }
            return String.join("\n", items);
        }
        return node.asText();
    }

    private String sanitizeJsonString(String jsonStr) {
        if (jsonStr == null) return "{}";
        jsonStr = jsonStr.trim();
        if (jsonStr.startsWith("```json")) {
            jsonStr = jsonStr.substring(7);
        } else if (jsonStr.startsWith("```")) {
            jsonStr = jsonStr.substring(3);
        }
        if (jsonStr.endsWith("```")) {
            jsonStr = jsonStr.substring(0, jsonStr.length() - 3);
        }
        jsonStr = jsonStr.trim();

        // Find first '{' and last '}'
        int firstBracket = jsonStr.indexOf('{');
        int lastBracket = jsonStr.lastIndexOf('}');
        if (firstBracket >= 0 && lastBracket > firstBracket) {
            jsonStr = jsonStr.substring(firstBracket, lastBracket + 1);
        }
        return jsonStr;
    }

    /**
     * Fallback method to generate a high-quality simulated summary by analyzing keywords in the transcript.
     */
    private Summary generateFallbackSummary(Meeting meeting, List<TranscriptLine> lines) {
        log.info("Generating dynamic heuristic summary for meeting: {} with {} lines", meeting.getTitle(), lines.size());
        
        List<String> speakers = lines.stream()
                .map(l -> l.getSpeaker() != null ? l.getSpeaker() : "Speaker")
                .distinct()
                .collect(Collectors.toList());

        List<String> decisions = new java.util.ArrayList<>();
        List<String> actionItems = new java.util.ArrayList<>();
        List<String> risks = new java.util.ArrayList<>();
        List<String> nextSteps = new java.util.ArrayList<>();

        // Bilingual keywords
        String[] decisionKeywords = {"agree", "agreed", "decide", "decided", "approve", "approved", "confirm", "confirmed", "conclude", "concluded", "settle", "settled", "resolved", "resolves", "اتفق", "قرر", "وافق", "اعتمد", "أكد", "تأكيد"};
        String[] actionKeywords = {"will do", "will write", "will create", "will check", "will investigate", "action item", "todo", "task", "assign", "responsible", "needs to", "fix", "update", "implement", "سأقوم", "سيفعل", "مهمة", "تعديل", "تحديث", "تصحيح", "يجب أن", "مطلوب"};
        String[] riskKeywords = {"risk", "issue", "problem", "blocker", "concern", "worry", "afraid", "fail", "slow", "danger", "warning", "difficult", "error", "bug", "مشكلة", "خطر", "صعوبة", "خطأ", "بطء", "تأخير", "تخوف", "عائق"};
        String[] nextStepKeywords = {"next step", "next steps", "moving forward", "after this", "then we will", "later we will", "tomorrow", "next week", "following up", "الخطوة القادمة", "الخطوات القادمة", "لاحقاً", "غداً", "الأسبوع القادم", "متابعة"};

        for (TranscriptLine line : lines) {
            String speaker = line.getSpeaker() != null ? line.getSpeaker() : "Speaker";
            String text = line.getText();
            if (text == null || text.trim().isEmpty()) {
                continue;
            }

            // Split line into sentences
            String[] sentences = text.split("(?<=[.!?؟])\\s+");
            for (String sentence : sentences) {
                sentence = sentence.trim();
                if (sentence.isEmpty()) {
                    continue;
                }

                String lowerSentence = sentence.toLowerCase();

                // Check decisions
                if (containsAny(lowerSentence, decisionKeywords)) {
                    decisions.add("• " + speaker + ": \"" + sentence + "\"");
                }
                
                // Check action items
                if (containsAny(lowerSentence, actionKeywords)) {
                    actionItems.add("• " + speaker + ": \"" + sentence + "\"");
                }

                // Check risks
                if (containsAny(lowerSentence, riskKeywords)) {
                    risks.add("• " + speaker + ": \"" + sentence + "\"");
                }

                // Check next steps
                if (containsAny(lowerSentence, nextStepKeywords)) {
                    nextSteps.add("• " + speaker + ": \"" + sentence + "\"");
                }
            }
        }

        // Build summaryText paragraph dynamically
        StringBuilder summaryText = new StringBuilder();
        summaryText.append("This meeting session titled '").append(meeting.getTitle()).append("' was conducted with ");
        if (speakers.isEmpty()) {
            summaryText.append("participants");
        } else {
            summaryText.append(String.join(", ", speakers));
        }
        summaryText.append(". The session recorded ").append(lines.size()).append(" live transcript segment(s). ");

        // Extract a few long/substantive lines to form a basic narrative
        List<String> keyPhrases = lines.stream()
                .map(TranscriptLine::getText)
                .filter(t -> t != null && t.trim().length() > 20)
                .limit(3)
                .collect(Collectors.toList());

        if (!keyPhrases.isEmpty()) {
            summaryText.append("During the discussion, the key topics mentioned were: ");
            for (int i = 0; i < keyPhrases.size(); i++) {
                String phrase = keyPhrases.get(i).trim();
                // Strip trailing punctuation
                if (phrase.endsWith(".") || phrase.endsWith("?") || phrase.endsWith("!") || phrase.endsWith("؟")) {
                    phrase = phrase.substring(0, phrase.length() - 1);
                }
                summaryText.append("\"").append(phrase).append("\"");
                if (i < keyPhrases.size() - 1) {
                    summaryText.append(", and ");
                }
            }
            summaryText.append(". ");
        } else {
            summaryText.append("The participants discussed general project topics and coordinated action items. ");
        }

        summaryText.append("The system analyzed the discussion points dynamically to compile the meeting intelligence report below.");

        // Fallbacks for empty categories
        if (decisions.isEmpty()) {
            decisions.add("• Discussed the main goals of the meeting session: \"" + meeting.getTitle() + "\".");
        }
        if (actionItems.isEmpty()) {
            actionItems.add("• Follow up on the topics discussed in the session.");
        }
        if (risks.isEmpty()) {
            risks.add("• No major risks or blockers were explicitly mentioned during the session.");
        }
        if (nextSteps.isEmpty()) {
            nextSteps.add("• Continue development and implementation based on the session discussion.");
        }

        Summary summary = Summary.builder()
                .meeting(meeting)
                .summaryText(summaryText.toString())
                .keyDecisions(String.join("\n", decisions))
                .actionItems(String.join("\n", actionItems))
                .risks(String.join("\n", risks))
                .nextSteps(String.join("\n", nextSteps))
                .generatedAt(Instant.now())
                .build();

        return summaryRepository.save(summary);
    }

    private boolean containsAny(String text, String[] keywords) {
        for (String keyword : keywords) {
            if (text.contains(keyword)) {
                return true;
            }
        }
        return false;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class OllamaResponse {
        private String response;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class InnerSummaryJson {
        private com.fasterxml.jackson.databind.JsonNode summary;
        private com.fasterxml.jackson.databind.JsonNode decisions;
        private com.fasterxml.jackson.databind.JsonNode action_items;
        private com.fasterxml.jackson.databind.JsonNode risks;
        private com.fasterxml.jackson.databind.JsonNode next_steps;
    }
}
