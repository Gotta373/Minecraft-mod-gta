package com.maniaccity.library;

import com.maniaccity.api.DisposalMethod;
import com.maniaccity.api.SimpleRegistry;
import com.maniaccity.disposal.BuryMethod;
import com.maniaccity.disposal.DismemberMethod;
import com.maniaccity.disposal.FeedPigsMethod;
import com.maniaccity.disposal.FrameMethod;
import com.maniaccity.disposal.HarvestOrgansMethod;
import com.maniaccity.disposal.IncinerateMethod;

/**
 * === DISPOSAL LIBRARY ===
 * A disposal method reacts to a right click on a corpse/entity/block. Write a class extending
 * BaseDisposal (see com.maniaccity.disposal), implement tryDispose, add one line here.
 * Methods are tried in registration order; the first one returning true wins.
 */
public final class DisposalMethods {
    private DisposalMethods() {}

    public static final SimpleRegistry<DisposalMethod> REGISTRY = new SimpleRegistry<>("disposal method");

    public static final DisposalMethod HARVEST_ORGANS = REGISTRY.register(new HarvestOrgansMethod());
    public static final DisposalMethod DISMEMBER = REGISTRY.register(new DismemberMethod());
    public static final DisposalMethod BURY = REGISTRY.register(new BuryMethod());
    public static final DisposalMethod FEED_PIGS = REGISTRY.register(new FeedPigsMethod());
    public static final DisposalMethod INCINERATE = REGISTRY.register(new IncinerateMethod());
    public static final DisposalMethod FRAME = REGISTRY.register(new FrameMethod());

    public static void bootstrap() {}
}
