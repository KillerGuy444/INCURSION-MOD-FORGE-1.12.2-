package br.ara.incursion.proxy;

import br.ara.incursion.network.IncursionState;

public class CommonProxy {
    public void preInit() {}

    public void handleState(IncursionState state) {}

    public void registerDimension(int id) {}

    public void strike(int x, int y, int z) {}

    public void missile(int x, int y, int z, int kind) {}

    public void toggleTimer() {}

    public void floating(int x, int y, int z, int block) {}
}
