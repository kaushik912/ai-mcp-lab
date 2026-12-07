import logging

from google.adk.agents.callback_context import CallbackContext
from google.adk.models import LlmResponse, LlmRequest

# Set up logging once, at import. Use Cloud Logging when GCP credentials (ADC)
# are available; otherwise fall back to printing logs in the terminal.
try:
    import google.cloud.logging
    cloud_logging_client = google.cloud.logging.Client()
    cloud_logging_client.setup_logging()
except Exception as e:  # missing package or DefaultCredentialsError
    cloud_logging_client = None
    logging.basicConfig(level=logging.INFO, format="%(levelname)s %(message)s")
    logging.warning("Cloud Logging unavailable (%s); logging to terminal.", type(e).__name__)

def log_query_to_model(callback_context: CallbackContext, llm_request: LlmRequest):
    if llm_request.contents and llm_request.contents[-1].role == 'user':
        if llm_request.contents[-1].parts[-1].text:
            last_user_message = llm_request.contents[-1].parts[0].text
            logging.info(f"[query to {callback_context.agent_name}]: " + last_user_message)

def log_model_response(callback_context: CallbackContext, llm_response: LlmResponse):
    if llm_response.content and llm_response.content.parts:
        for part in llm_response.content.parts:
            if part.text:
                logging.info(f"[response from {callback_context.agent_name}]: " + part.text)
            elif part.function_call:
                logging.info(f"[function call from {callback_context.agent_name}]: " + part.function_call.name)

