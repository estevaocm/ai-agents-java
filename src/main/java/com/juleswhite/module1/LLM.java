package com.juleswhite.module1;

import java.io.IOException;
import java.net.URISyntaxException;
import java.util.List;

import com.openai.client.OpenAIClient;
import com.openai.client.okhttp.OpenAIOkHttpClient;
import com.openai.models.ChatModel;
import com.openai.models.chat.completions.ChatCompletion;
import com.openai.models.chat.completions.ChatCompletionAssistantMessageParam;
import com.openai.models.chat.completions.ChatCompletionCreateParams;
import com.openai.models.chat.completions.ChatCompletionSystemMessageParam;
import com.openai.models.chat.completions.ChatCompletionUserMessageParam;

import io.github.ollama4j.Ollama;
import io.github.ollama4j.exceptions.OllamaException;
import io.github.ollama4j.models.chat.OllamaChatMessageRole;
import io.github.ollama4j.models.chat.OllamaChatRequest;
import io.github.ollama4j.models.chat.OllamaChatResult;
import io.github.ollama4j.models.request.ThinkMode;


public class LLM {

    /**
     * Generates an LLM response based on the provided messages.
     *
     * Why do it this way instead of using OpenAI directly?
     * ------------------------------------------------------
     * This method implements a critical abstraction layer that decouples the application's
     * business logic from any specific LLM provider. This architectural decision offers
     * several significant advantages:
     *
     * 1. Provider Independence: By using our own Message abstraction, we can easily switch
     *    between different LLM providers (OpenAI, Anthropic, Google, etc.) without changing
     *    any code in the rest of the application. Only this method needs modification.
     *
     * 2. API Evolution Protection: LLM provider APIs frequently change. This abstraction
     *    insulates the rest of the codebase from these changes. If OpenAI deprecates an
     *    API or changes its data structures, we only need to update this single method.
     *
     * 3. Testing and Mocking: This approach makes testing significantly easier. We can
     *    mock this method with predictable responses for unit tests without needing to
     *    stub complex provider-specific APIs.
     *
     * 4. Cost Control: We can easily implement fallback strategies, rate limiting, or
     *    routing logic to different models/providers based on cost or performance needs
     *    without affecting the consumer code.
     *
     * 5. Observability: This centralized method provides a single point for adding logging,
     *    metrics, error handling, and monitoring for all LLM interactions.
     *
     * 6. Future-Proofing: As new LLM providers emerge or as we develop internal models,
     *    we can integrate them seamlessly by just adapting this method.
     *
     * Example future extension:
     * ```java
     * if (useAnthropic) {
     *     return AnthropicAdapter.generateResponse(messages);
     * } else if (useInternalModel) {
     *     return InternalModelAdapter.generateResponse(messages);
     * } else {
     *     // Current OpenAI implementation
     * }
     * ```
     *
     * @param messages List of Message objects containing role and content.
     * @return The generated response as a String.
     */
    public String generateResponseGpt(List<Message> messages) {
        // Initialize OpenAI client using environment variables
        OpenAIClient client = OpenAIOkHttpClient.fromEnv();
        if(client == null) {
        	throw new IllegalStateException("OpenAIClient");
        }
        
        // Transform custom Message objects to OpenAI's ChatCompletionMessageParam objects
        ChatCompletionCreateParams.Builder paramsBuilder = ChatCompletionCreateParams.builder()
                .model(ChatModel.GPT_4_1)
                .maxTokens(1024);

        // Add messages individually to the builder
        for (Message message : messages) {
            if (message.getRole().equals("system")) {
                ChatCompletionSystemMessageParam systemMsg = ChatCompletionSystemMessageParam.builder()
                        .content(message.getContent())
                        .build();
                paramsBuilder.addMessage(systemMsg);
            } else if (message.getRole().equals("user")) {
                ChatCompletionUserMessageParam userMsg = ChatCompletionUserMessageParam.builder()
                        .content(message.getContent())
                        .build();
                paramsBuilder.addMessage(userMsg);
            } else {
                // For assistant or other roles, use ChatCompletionAssistantMessageParam
                ChatCompletionAssistantMessageParam assistantMsg = ChatCompletionAssistantMessageParam.builder()
                        .content(message.getContent())
                        .build();
                paramsBuilder.addMessage(assistantMsg);
            }
        }

        // Get completion response
        ChatCompletion completion = client.chat().completions().create(paramsBuilder.build());

        // Return content from first choice
        return completion.choices().get(0).message().content().get();
    }
    
    public String generateResponse(List<Message> messages) throws OllamaException {
    	
    	Ollama ollama = new Ollama();
    	ollama.setRequestTimeoutSeconds(300);//default 10
    	
    	OllamaChatRequest paramsBuilder = OllamaChatRequest.builder()
    			.withModel("qwen3.5:9b")
    			.withThinking(ThinkMode.DISABLED);
    	
        // Add messages individually to the builder
        for (Message message : messages) {
            if ("system".equalsIgnoreCase(message.getRole().trim())) {
                paramsBuilder.withMessage(OllamaChatMessageRole.SYSTEM, message.getContent());
                
            } else if ("user".equalsIgnoreCase(message.getRole().trim())) {
                paramsBuilder.withMessage(OllamaChatMessageRole.USER, message.getContent());
                
            } else {
            	paramsBuilder.withMessage(OllamaChatMessageRole.ASSISTANT, message.getContent());
            }
        }
        
        OllamaChatResult res = ollama.chat(paramsBuilder.build(), null);
        System.out.println(res);
        System.out.println((res.getResponseModel().getTotalDuration() / 1_000_000_000.0) + " seconds");
        return res.getResponseModel().getMessage().getResponse();
    }
    
    private static void testOllama() throws IOException, InterruptedException, URISyntaxException, OllamaException {
    	
    	Ollama ollama = new Ollama();
    	ollama.setRequestTimeoutSeconds(300);//default 10
    	System.out.println(ollama.listModels().toString());
    	/*
		{
		  "name" : "qwen3.5:9b",
		  "model" : "qwen3.5:9b",
		  "digest" : "56671c2ab9385f9cfcb404638e32cd62d88e3501d44822208363c010179a3c90",
		  "size" : 6550825550,
		  "modelVersion" : "9b",
		  "modelName" : "qwen3.5",
		  "modified_at" : 1796320966.974524200,
		  "expires_at" : null,
		  "details" : {
		    "format" : "gguf",
		    "family" : "qwen35",
		    "families" : [ "qwen35" ],
		    "parameter_size" : "9.0B",
		    "quantization_level" : "Q4_K_M"
		  } 
    	 */
    	OllamaChatRequest req = OllamaChatRequest.builder()
    			.withModel("qwen3.5:9b")
    			.withThinking(ThinkMode.DISABLED)
    			.withMessage(OllamaChatMessageRole.USER, "What is the capital of France?")
    			.build();
    	OllamaChatResult res = ollama.chat(req, null);
    	System.out.println(res);
    	System.out.println((res.getResponseModel().getTotalDuration() / 1_000_000_000.0) + " seconds");
    	
    	/*
		{
		  "chatHistory" : [ {
		    "role" : "user",
		    "thinking" : null,
		    "images" : null,
		    "content" : "What is the capital of France?",
		    "tool_calls" : [ ]
		  }, {
		    "role" : "assistant",
		    "thinking" : "Thinking Process:\n\n1.  **Identify the core question:** The user is asking \"What is the capital of France?\"\n2.  **Access knowledge base:** Retrieve information about France's capital city.\n3.  **Verify the information:** The capital of France is Paris.\n4.  **Formulate the answer:** State the answer clearly and concisely.\n5.  **Final Output:** \"The capital of France is Paris.\" or similar.cw",
		    "images" : null,
		    "content" : "The capital of France is **Paris**.",
		    "tool_calls" : null
		  } ],
		  "responseModel" : {
		    "model" : "qwen3.5:9b",
		    "done" : true,
		    "context" : null,
		    "error" : null,
		    "message" : {
		      "role" : "assistant",
		      "thinking" : "Thinking Process:\n\n1.  **Identify the core question:** The user is asking \"What is the capital of France?\"\n2.  **Access knowledge base:** Retrieve information about France's capital city.\n3.  **Verify the information:** The capital of France is Paris.\n4.  **Formulate the answer:** State the answer clearly and concisely.\n5.  **Final Output:** \"The capital of France is Paris.\" or similar.cw",
		      "images" : null,
		      "content" : "The capital of France is **Paris**.",
		      "tool_calls" : null
		    },
		    "created_at" : "2026-12-03T22:07:17.0149831Z",
		    "done_reason" : "stop",
		    "total_duration" : 40082174500,
		    "load_duration" : 34748285300,
		    "prompt_eval_duration" : 292597000,
		    "eval_duration" : 5020250000,
		    "prompt_eval_count" : 17,
		    "eval_count" : 110
		  }
		}
		36.0822171 seconds
    	 */
    }

    public static void main(String[] args) throws Exception {
    	testOllama();
	}

}
