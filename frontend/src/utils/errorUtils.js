/**
 * Parses Spring Boot ApiErrorResponse payloads into a top-level message and fieldErrors map.
 */
export function extractApiError(error, fallbackMessage = 'Something went wrong. Please try again.') {
  const data = error?.response?.data;
  if (!data) {
    return {
      message: error?.message === 'Network Error'
        ? 'Unable to reach FlySmart server. Please ensure the backend is running.'
        : fallbackMessage,
      fieldErrors: {},
    };
  }

  return {
    message: data.message || fallbackMessage,
    fieldErrors: data.fieldErrors || {},
  };
}
