package com.maniaccity.car;

/** Client-side input that vanilla does not give a vehicle: the handbrake (space bar). */
public final class CarInput {
    private CarInput() {}
    public static volatile boolean handbrake;
}
