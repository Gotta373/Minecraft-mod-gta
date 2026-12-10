package com.maniaccity.library;

import com.maniaccity.api.Mechanic;
import com.maniaccity.api.SimpleRegistry;
import com.maniaccity.mechanic.BloodMechanic;
import com.maniaccity.mechanic.BusinessMechanic;
import com.maniaccity.mechanic.DiscoveryMechanic;
import com.maniaccity.mechanic.DispatchMechanic;
import com.maniaccity.mechanic.JailMechanic;
import com.maniaccity.mechanic.TrialMechanic;
import com.maniaccity.mechanic.DisposalMechanic;
import com.maniaccity.mechanic.InvestigationMechanic;
import com.maniaccity.mechanic.MissingPersonMechanic;
import com.maniaccity.mechanic.SmellMechanic;
import com.maniaccity.mechanic.TrustMechanic;
import com.maniaccity.mechanic.VillageConversionMechanic;
import com.maniaccity.mechanic.WitnessMechanic;
import net.minecraftforge.common.MinecraftForge;

/**
 * === MECHANIC LIBRARY ===
 * A mechanic is a class extending BaseMechanic with @SubscribeEvent methods and/or onServerTick.
 * Add one line to bootstrap(); it is registered on the Forge event bus and ticked automatically.
 */
public final class Mechanics {
    private Mechanics() {}

    public static final SimpleRegistry<Mechanic> REGISTRY = new SimpleRegistry<>("mechanic");

    private static void add(Mechanic m) {
        try {
            REGISTRY.register(m);
            MinecraftForge.EVENT_BUS.register(m);
        } catch (Throwable t) {
            com.maniaccity.ManiacCity.LOGGER.error("[ManiacCity] mechanic {} failed to register", m.getClass().getSimpleName(), t);
        }
    }

    public static void bootstrap() {
        add(new WitnessMechanic());
        add(new DiscoveryMechanic());
        add(new InvestigationMechanic());
        add(new TrustMechanic());
        add(new SmellMechanic());
        add(new DisposalMechanic());
        add(new BloodMechanic());
        add(new BusinessMechanic());
        add(new MissingPersonMechanic());
        add(new VillageConversionMechanic());
        add(new DispatchMechanic());
        add(new com.maniaccity.mechanic.PropertyMechanic());
        add(new com.maniaccity.mechanic.InteractionMechanic());
        add(new com.maniaccity.mechanic.SocialMechanic());
        add(new com.maniaccity.mechanic.EconomyMechanic());
        add(new com.maniaccity.mechanic.DeliveryMechanic());
        add(new com.maniaccity.mechanic.UnderworldMechanic());
        add(new com.maniaccity.mechanic.TaxMechanic());
        add(new com.maniaccity.mechanic.PressMechanic());
        add(new com.maniaccity.mechanic.ClubMechanic());
        add(new com.maniaccity.mechanic.TrafficMechanic());
        add(new com.maniaccity.mechanic.HighwayMechanic());
        add(new com.maniaccity.transit.TransitService());
        add(new com.maniaccity.mechanic.OccupationMechanic());
        add(new com.maniaccity.mechanic.ArmyMechanic());
        add(new com.maniaccity.mechanic.GrowthMechanic());
        add(new com.maniaccity.civic.CivicMechanic());
        add(new com.maniaccity.mechanic.GuideMechanic());
        add(new TrialMechanic());
        add(new JailMechanic());
        add(new com.maniaccity.mechanic.CityRegistryMechanic());
    }
}
