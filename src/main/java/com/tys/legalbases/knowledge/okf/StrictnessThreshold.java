package com.tys.legalbases.knowledge.okf;

/** Los umbrales de similitud con los que se recupera el OKF, tal como los fijó legal. */
public enum StrictnessThreshold {

    LOW(0.30),
    // OKF concepts are YAML/markdown config (state machines, glossaries, agent
    // configs), lexically far from the natural-language case narrative used as
    // the query - MEDIUM (0.75) filtered out everything. 0.50 is defensible for
    // that vocabulary gap without admitting unrelated brains' noise.
    OKF(0.50),
    // La identidad del despacho --quien es la oficina, que rol profesional
    // ejerce, de que cerebro cuelga-- nunca se parece al relato de un caso, y
    // justamente por eso tiene que viajar siempre: la promesa es que el modelo
    // conozca el despacho, no que lo adivine si el texto casa. Se recupera por
    // filtro de tipo, con topK pequeno, asi que el umbral abierto no admite
    // ruido: solo deja pasar los nodos que ya se pidieron por su tipo.
    IDENTITY(0.0);

    private final double value;

    StrictnessThreshold(double value) {
        this.value = value;
    }

    public double getValue() {
        return value;
    }
}
