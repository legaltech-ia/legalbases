package com.tys.legalbases.knowledge.okf;

/** Thrown when the governing knowledge node declares ia_enabled=false: no LLM call may happen for that process. */
public class IaDisabledException extends RuntimeException {
    public IaDisabledException(String conceptId) {
        super("Knowledge node '" + conceptId + "' has ia_enabled=false: LLM calls are blocked for this process.");
    }
}
