package top.xuyangjerry.mcmod.lemonattack.neoforge.world;

import java.util.Random;
import static top.xuyangjerry.mcmod.lemonattack.neoforge.world.SilkLayout.*;

/** Two through ribbons share four fixed ports. The orthogonal lanes
 * remain separate at every crossing except a walkable flat junction. */
record SilkJunction(Kind kind,double inset,double height,double skew,double slope,
                    double leftRoll,double rightRoll) {
    enum Kind { FLAT, PINCH, BRIDGE, WEAVE }

    static SilkJunction plan(SilkSeed seed,int i,int j) {
        Kind k=seed.junction(i,j);
        Random rng=new Random(SilkSeed.mix(seed.at(i,j)^0xf8c094b72L));
        if (k==Kind.FLAT || k==Kind.PINCH) return new SilkJunction(k,0,0,0,0,0,0);
        double handed=rng.nextBoolean()?1:-1;
        double a=tilt(rng),b=tilt(rng);
        if (k==Kind.WEAVE) {
            // A lens in plan view, with opposite clearance signs at its
            // two ends. Crossing order reverses without changing sheets.
            return new SilkJunction(k,LANE+rng.nextDouble(24,34),0,0,
                    handed*rng.nextDouble(0.255,0.325),a,b);
        }
        // Rotate the crossing plane about the common longitudinal axis.
        // The separation and grade vectors stay perpendicular.
        double angle=rng.nextDouble(-1.48,1.48);
        double gap=rng.nextDouble(23,32),grade=handed*rng.nextDouble(0.31,0.41);
        return new SilkJunction(k,LANE-gap*Math.cos(angle),gap*Math.sin(angle),
                -grade*Math.sin(angle),grade*Math.cos(angle),a,b);
    }

    private static double tilt(Random random) {
        return random.nextInt(-2,3)*1.44+random.nextDouble(-0.23,0.23);
    }

    double flatOffset(double v) {
        return LANE*Math.sin(Math.PI*0.5*Math.clamp(v/END,-1,1));
    }
}
