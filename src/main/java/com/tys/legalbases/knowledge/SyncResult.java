package com.tys.legalbases.knowledge;

import java.util.List;

public record SyncResult(int upserted, int skipped, List<String> errors) {
}
