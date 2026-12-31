package top.xuyangjerry.mcmod.lemonattack.neoforge.world;

import net.minecraft.world.entity.MoverType;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import java.util.Map;
import java.util.WeakHashMap;

import static top.xuyangjerry.mcmod.lemonattack.neoforge.world.SilkSurface.Frame;

/** Position, velocity and contact normals live in mapped space. Only the
 * vanilla movement proxy is expressed in the original chunk coordinates. */
public final class SilkFlight {
    private static final ThreadLocal<Map<Player,SilkFlight>> STATES = ThreadLocal.withInitial(WeakHashMap::new);
    private Quaternionf previous, current;
    private Vec3 last;
    private long tick;
    private Vec3 eyeBefore, eyeAfter;
    private Vec3 center;
    private Vec3 previousMotion, mappedMotion;
    // Retain the unbounded inverse even when the vanilla Y proxy is clamped.
    private Vec3 inverseHint;
    private Vec3 savedVelocity, expectedFeet;
    private boolean ready;

    static boolean ready(Player p) {
        var state=STATES.get().get(p);
        return state!=null && state.ready && state.last!=null && state.last.distanceToSqr(p.position())<16;
    }

    // This ordered marker precedes the matching vanilla position packet.
    // Snapshot velocity here, including impulses applied after sendPosition.
    static void expectRebase(Player p,Vec3 feet) {
        var state=STATES.get().get(p);
        if (state==null || !SilkSurface.active(p.level())) return;
        state.expectedFeet=feet;
        state.savedVelocity=p.getDeltaMovement();
    }

    public static void finishRebase(Player p) {
        var state=STATES.get().get(p);
        if (state==null || state.expectedFeet==null) return;
        Vec3 feet=state.expectedFeet;
        state.expectedFeet=null;
        if (feet.distanceToSqr(p.position())>1e-6 || !SilkSurface.active(p.level())) return;
        state.last=feet;
        state.inverseHint=feet.add(0,state.half,0);
        if (state.savedVelocity!=null) p.setDeltaMovement(state.savedVelocity);
    }

    private double half;
    private boolean powered;
    private Vec3 support;
    // A fast inverted landing may finish before the camera has rolled.
    // The standing capsule must expand away from the contacted surface.
    private Vec3 landingUp;
    private double landingEye;

    private SilkFlight(Frame f) {
        previous = current = SilkTransit.orientation(f);
    }

    public static void clear(Player p) {
        STATES.get().remove(p);
    }

    public static Frame view(Player p, Vec3 eye, double t, float partial) {
        SilkTransit crossing = SilkTransit.get(p);
        if (crossing != null && crossing.valid(p)) {
            Vec3 feet = p.getPosition(partial);
            return crossing.pose(crossing.progress(feet),eye.y-feet.y,t);
        }
        if (p instanceof net.minecraft.server.level.ServerPlayer server) {
            Frame pose=SilkPose.get(server);
            if (pose!=null) return pose;
        }
        SilkFlight flight = STATES.get().get(p);
        if (flight == null || flight.last == null || p.position().distanceToSqr(flight.last)>64
                || p.tickCount-flight.tick>2) {
            Frame f = SilkSurface.frame(eye,t);
            return new Frame(SilkSurface.world(eye,t),f.right(),f.up(),f.forward());
        }
        Quaternionf orientation = new Quaternionf(flight.previous).slerp(flight.current,partial);
        Vec3 position = SilkSurface.world(eye,t);
        if (flight.eyeAfter != null) position = flight.eyeBefore.lerp(flight.eyeAfter,partial);
        return SilkTransit.basis(position,orientation);
    }

    /** Displacement after collision, before inverse projection and proxy height limits. */
    public static Vec3 mappedMotion(Player p,double t,float partial) {
        SilkFlight state=STATES.get().get(p);
        if (state!=null && state.mappedMotion!=null && state.last!=null
                && p.position().distanceToSqr(state.last)<=16 && p.tickCount-state.tick<=2) {
            return state.previousMotion==null ? state.mappedMotion : state.previousMotion.lerp(state.mappedMotion,partial);
        }
        // Remote players interpolate in storage coordinates. Project both
        // endpoints, excluding teleports and initial entity synchronization.
        Vec3 from=p.getPosition(0);
        Vec3 delta=SilkSurface.world(p.position(),t).subtract(SilkSurface.world(from,t));
        if (delta.lengthSqr()>1e-6 && delta.lengthSqr()<=32*32) return delta;
        return SilkSurface.frame(p.position(),t).global(p.getViewVector(partial));
    }

    /** Parallel transport: follow the shortest change in up, retaining yaw.
     * A vanishing field cannot choose an orientation. */
    static Quaternionf align(Quaternionf rotation, Vec3 desiredUp, double maxTurn) {
        return align(rotation,desiredUp,maxTurn,0.32);
    }

    static Quaternionf follow(Quaternionf rotation,Vec3 desiredUp,double clearance) {
        // Vary both the angular speed limit and the small-angle response.
        // Smooth through liftoff and touchdown without a grounded-mode switch.
        double near=1/(1+Math.max(0,clearance)*0.65);
        return align(rotation,desiredUp,0.037+0.111*near,0.115+0.355*near);
    }

    private static Quaternionf align(Quaternionf rotation,Vec3 desiredUp,double maxTurn,double gain) {
        if (desiredUp.lengthSqr()<1e-8) return new Quaternionf(rotation);
        Frame frame = SilkTransit.basis(Vec3.ZERO,rotation);
        Vec3 target = desiredUp.normalize();
        double dot = Math.clamp(frame.up().dot(target),-1,1);
        Vec3 axis = frame.up().cross(target);
        // Vec3.normalize returns zero below 1e-4. Passing that axis to
        // rotationAxis poisons the camera and vanilla view bob with NaNs.
        if (axis.lengthSqr()<1e-8) {
            if (dot>=0) return new Quaternionf(rotation);
            axis = frame.forward();
        }
        double angle = Math.min(maxTurn,Math.atan2(frame.up().cross(target).length(),dot)*gain);
        return new Quaternionf().rotationAxis((float)angle,axis.normalize().toVector3f()).mul(rotation).normalize();
    }

    public static boolean travel(Player p,Vec3 input) {
        if (!p.isLocalPlayer()) return false;
        if (!SilkSurface.active(p.level()) || p.isPassenger() || p.isSpectator() || !p.isAlive()
                || p.isInFluidType() || p.onClimbable() || p.hasEffect(MobEffects.LEVITATION)) {
            clear(p);
            return false;
        }
        double t = SilkSurface.phase(p.level(),0);
        SilkTransit crossing = SilkTransit.get(p);
        if (crossing!=null && p.getAbilities().flying) {
            // The second space press can arrive during the first jump.
            double u=crossing.progress(p.position());
            Frame pose=crossing.pose(u,p.getEyeHeight(),t);
            SilkFlight state=new SilkFlight(pose);
            state.half=p.getBbHeight()*0.5;
            state.center=pose.center().add(pose.up().scale(state.half-p.getEyeHeight()));
            state.eyeAfter=pose.center();
            STATES.get().put(p,state);
            SilkTransit.clear(p);
        } else if (crossing!=null && crossing.valid(p)) {
            clear(p);
            double distance=p.getY()-crossing.start.y;
            double speed=crossing.nextSpeed(p,distance,p.getDeltaMovement().y,t);
            double step=Math.clamp(crossing.span-distance,0,speed);
            p.setDeltaMovement(0,speed,0);
            p.move(MoverType.SELF,new Vec3(0,step,0));
            p.resetFallDistance();
            if (p.verticalCollision && step>0.001) {
                SilkTransit.clear(p);
                p.setDeltaMovement(Vec3.ZERO);
            }
            return true;
        }
        SilkFlight state=STATES.get().get(p);
        if (state==null || state.last!=null && (p.position().distanceToSqr(state.last)>16
                || p.tickCount-state.tick>2)) {
            Frame f=SilkSurface.frame(p.position(),t);
            state=new SilkFlight(f);
            state.half=p.getBbHeight()*0.5;
            Vec3 foot=SilkSurface.world(p.position(),t);
            state.center=foot.add(f.up().scale(state.half));
            state.eyeAfter=foot.add(f.up().scale(p.getEyeHeight()));
            STATES.get().put(p,state);
        }
        state.step(p,input,t);
        return true;
    }

    private void step(Player p,Vec3 input,double time) {
        tick=p.tickCount;
        previous=new Quaternionf(current);
        eyeBefore=eyeAfter;
        boolean flying=p.getAbilities().flying;
        boolean glide=p.isFallFlying() && !flying;
        Frame frame=SilkTransit.basis(center,current);
        double radius=p.getBbWidth()*0.5;
        double newHalf=p.getBbHeight()*0.5;
        // After a teleport, neighboring client chunks can arrive several ticks
        // apart. Do not mistake a missing chunk for an exposed silk edge.
        ready=SilkCollision.loaded(p,Vec3.ZERO) && SilkCollision.loaded(p,center,Vec3.ZERO);
        if (!ready) {
            previousMotion=mappedMotion=null;
            p.setDeltaMovement(Vec3.ZERO);
            last=p.position();
            return;
        }
        if (flying || glide || !p.onGround()) landingUp=null;
        Vec3 bodyUp=landingUp==null ? frame.up() : landingUp;
        if (newHalf!=half) {
            center=center.add(bodyUp.scale(newHalf-half));
            half=newHalf;
        }
        Vec3 local=p.getDeltaMovement();
        Vec3 velocity=frame.global(local);
        Vec3 gravity=Vec3.ZERO;
        SilkGravity.Reading reading=null;
        Vec3 motion;
        boolean grounded=p.onGround() && !powered && !glide && !flying;
        boolean jump=grounded && local.y>0.12;
        if (flying) {
            // LocalPlayer already added the vertical input. Never derive a
            // heading from a possibly folded or singular inverse transform.
            double accel=p.getAbilities().getFlyingSpeed()*(p.isSprinting()?2:1);
            Vec3 right=new Vec3(1,0,0).yRot(-p.getYRot()*Mth.DEG_TO_RAD);
            Vec3 wish=right.scale(input.x).add(p.getLookAngle().scale(input.z));
            wish=wish.scale(1/Math.max(1,wish.length()));
            // Match vertical thrust to the stronger vanilla Y damping.
            Vec3 speed=local.add(wish.multiply(accel,accel*4.0,accel));
            motion=frame.global(speed);
        } else {
            double g=p.getGravity();
            if (local.y<=0 && p.hasEffect(MobEffects.SLOW_FALLING)) g=Math.min(g,0.01);
            reading=SilkGravity.sample(p,center,bodyUp,time);
            Vec3 field=reading.force();
            gravity=field.scale(g);
            if (glide) {
                motion=glide(velocity,frame.global(p.getLookAngle()),gravity);
            } else {
                Vec3 inputLocal=new Vec3(input.x,0,input.z).yRot(-p.getYRot()*Mth.DEG_TO_RAD);
                Vec3 wish=frame.global(inputLocal.scale(1/Math.max(1,inputLocal.length())));
                if (grounded && !jump) {
                    Vec3 normal=support==null ? frame.up() : support;
                    Vec3 tangent=velocity.subtract(normal.scale(velocity.dot(normal)));
                    Vec3 push=wish.subtract(normal.scale(wish.dot(normal)));
                    // Static friction cancels tangential attraction at rest.
                    motion=tangent.scale(0.54).add(push.scale(p.getSpeed())).subtract(normal.scale(0.06));
                } else {
                    Vec3 air=velocity.add(wish.scale(0.02));
                    // Deep in the void retain normal falling, but never override
                    // an underside's attraction using a raw storage Y cutoff.
                    if (field.lengthSqr()<1e-10 && center.y<p.level().getMinBuildHeight()+32)
                        gravity=new Vec3(0,-g,0);
                    motion=jump ? air : air.add(gravity);
                }
            }
        }
        if (motion.lengthSqr()>32*32) motion=motion.normalize().scale(32);
        if (motion.lengthSqr()>0.25 && (!SilkCollision.loaded(p,center,motion) || !SilkCollision.loaded(p,
                SilkSurface.inverseOn(center.add(motion),inverseHint==null ? p.position().add(0,half,0) : inverseHint,SilkTerrain.index(p.getY()))
                        .subtract(p.position())))) motion=Vec3.ZERO;
        var collider=new SilkCollision(p,center,motion,time);
        var result=glide ? collider.glide(p,center,motion,frame.up(),2*half,radius)
                : collider.move(center,motion,bodyUp,2*half,radius,grounded && !jump);
        if (grounded && !jump) {
            if (input.horizontalDistanceSqr()>0.01)
                result=tryStep(collider,result,motion,bodyUp,radius);
            // Keep probing during deceleration. Releasing W at the join of
            // two stair segments must not remove the last supporting plane.
            if (result.support()==null && support!=null && !p.isShiftKeyDown())
                result=roundEdge(collider,result,motion,bodyUp,radius);
        }
        previousMotion=glide ? mappedMotion : null;
        mappedMotion=glide ? result.center().subtract(center) : null;
        center=result.center();
        support=result.support();
        boolean landed=support!=null && !flying;
        if (glide && landed) {
            landingUp=support;
            landingEye=p.getEyeHeight();
            reading=SilkGravity.sample(p,center,support,time);
        }
        if (reading!=null) {
            // Use the same continuous normal on both sides of a jump.
            // Contact normals only resolve the capsule against actual blocks.
            Vec3 up=gravity.length()<0.003 ? Vec3.ZERO : gravity.normalize().scale(-1);
            double distance=reading.clearance();
            if (reading.up().lengthSqr()>0.5) {
                double near=Math.clamp((5-distance)/2.5,0,1);
                up=up.lerp(reading.up(),near*near*(3-2*near));
            }
            if (glide && !landed) {
                // Bank only on approach, leaving free flight in the gap stable.
                double approach=Math.clamp((8-distance)/6,0,1);
                double rate=approach*approach*(3-2*approach);
                current=align(current,up,0.115*rate,0.2*rate);
            } else {
                current=follow(current,up,distance);
            }
        }
        Frame next=SilkTransit.basis(center,current);
        if (landingUp!=null) {
            if (!landed || next.up().dot(support)>0.995) landingUp=null;
            else landingUp=support;
        }
        Vec3 speed=next.local(result.velocity());
        if (flying) speed=speed.multiply(0.91,0.60,0.91);
        else if (!glide && !landed) speed=speed.multiply(0.97,0.98,0.97);
        if (landed && !jump) speed=speed.multiply(1,0,1);
        if (glide && landed && speed.length()>0.35) speed=speed.normalize().scale(0.35);
        moveProxy(p,landed,result.block(),time);
        p.setOnGround(landed);
        p.setDeltaMovement(speed);
        if (flying || landed || glide) p.resetFallDistance();
        if (glide && landed) p.stopFallFlying();
        last=p.position();
        powered=flying;
        Vec3 eyeUp=landingUp==null ? next.up() : landingUp;
        // The body stands immediately for clearance. Ease the eye out of
        // the glide pose so that the first standing frame doesn't jump.
        double eyeHeight=p.getEyeHeight();
        if (landed && landingEye>0 && landingEye<eyeHeight) {
            landingEye=Math.min(eyeHeight,landingEye+0.26);
            eyeHeight=landingEye;
        } else if (!glide || !landed) {
            landingEye=0;
        }
        eyeAfter=center.add(eyeUp.scale(eyeHeight-half));
    }

    // A vertical ray misses the block just as the foot rolls over a convex
    // edge. Sweep back toward the last contact instead. Limit the arc length
    // to what the camera can follow, and never snap across a gap.
    private SilkCollision.Result roundEdge(SilkCollision mesh, SilkCollision.Result free,
                                           Vec3 motion,Vec3 up,double radius) {
        Vec3 along=motion.subtract(support.scale(motion.dot(support)));
        if (along.length()>0.45) return free;
        // On a diagonal wall the last block normal may differ from the
        // averaged up vector even at rest. Recheck that actual contact.
        boolean stopped=along.lengthSqr()<1e-6;
        Vec3 step=stopped ? Vec3.ZERO : along.normalize().scale(Math.min(along.length(),half*0.11));
        // If the toe has already passed the corner, shorten the stride
        // while the body catches up. Each attempt needs a real contact.
        for (int i=0;i<3;i++,step=step.scale(0.5)) {
            Vec3 next=center.add(step);
            Vec3 probe=support.scale(stopped ? -0.04 : -0.39).subtract(step.scale(0.6));
            var hit=mesh.sweep(next,probe,up,2*half,radius);
            if (hit==null || hit.normal().dot(support)<0.45 || hit.normal().dot(up)<0.08) {
                if (stopped) break;
                continue;
            }
            Vec3 surface=next.add(probe.scale(hit.fraction())).add(hit.normal().scale(0.002));
            return new SilkCollision.Result(surface,SilkCollision.slide(step,hit.normal()),hit.normal(),hit.block());
        }
        return free;
    }

    private SilkCollision.Result tryStep(SilkCollision mesh,SilkCollision.Result flat,Vec3 motion,Vec3 up,double radius) {
        Vec3 along=motion.subtract(up.scale(motion.dot(up)));
        if (flat.center().subtract(center).dot(along)>along.lengthSqr()*0.7) return flat;
        Vec3 rise=up.scale(1.15);
        if (mesh.sweep(center,rise,up,half*2,radius)!=null) return flat;
        Vec3 above=center.add(rise);
        if (mesh.sweep(above,along,up,half*2,radius)!=null) return flat;
        Vec3 down=up.scale(-1.38);
        Vec3 dest=above.add(along);
        var hit=mesh.sweep(dest,down,up,half*2,radius);
        if (hit==null || hit.normal().dot(up)<0.7) return flat;
        return new SilkCollision.Result(dest.add(down.scale(hit.fraction())).add(up.scale(0.002)),
                along,hit.normal(),hit.block());
    }

    // Inverting an elevated sheet can put the storage proxy below the
    // kill plane while the camera is still hundreds of blocks above it.
    // Reserve a band just above the dimension floor. Below that band use
    // mapped altitude, so a real fall into the void still reaches vanilla.
    static double proxyHeight(double storageY,double mappedY,int floor) {
        double guard=floor+8;
        return mappedY<guard ? mappedY : Math.max(guard,storageY);
    }

    private void moveProxy(Player p,boolean landed,BlockPos contact,double t) {
        Vec3 feet=p.position();
        Vec3 guess=feet.add(0,half,0);
        int layer=SilkTerrain.index(guess.y);
        Vec3 target=SilkSurface.inverseOn(center,inverseHint==null ? guess : inverseHint,layer);
        // Y may legitimately lag the inverse during a dive and recovery.
        boolean local=target.subtract(guess).horizontalDistanceSqr()<64
                && SilkSurface.layout().project(target.x,target.y,target.z,layer).distanceToSqr(center)<1e-5;
        inverseHint=local ? target : null;
        Vec3 delta;
        if (local) {
            delta=target.subtract(guess);
            if (landed && contact!=null) {
                double face=support.dot(SilkSurface.frame(target,t).up());
                if (Math.abs(face)>0.7 && Math.abs(contact.getX()-target.x)<2) {
                    Vec3 foot=SilkSurface.inverse(center.subtract(support.scale(half)),target,t);
                    // The vanilla box always extends toward +Y. On an inverted
                    // road its top must clear the bottom face before moving in.
                    double y=foot.y;
                    if (Math.abs(y-Math.rint(y))<0.16) y=Math.rint(y);
                    if (face<0) {
                        double height=p.isFallFlying()
                                ? p.getDimensions(net.minecraft.world.entity.Pose.STANDING).height() : p.getBbHeight();
                        y=Math.min(y,contact.getY())-height-0.002;
                    }
                    Vec3 adjusted=new Vec3(foot.x,y,foot.z).subtract(feet);
                    if (adjusted.lengthSqr()<4) delta=adjusted;
                }
            }
        } else {
            Vec3 chart=SilkSurface.chart(center,t);
            Vec3 offset=chart.subtract(feet);
            delta=new Vec3(offset.x,0,offset.z).scale(Math.min(1,1.5/Math.max(1e-8,offset.horizontalDistance())));
        }
        double y=proxyHeight(feet.y+delta.y,center.y-half,p.level().getMinBuildHeight());
        // Avoid stepping into another storage chart in free flight. The
        // actual body keeps moving. Only a server-confirmed rebase changes
        // chart, with the camera, velocity and orientation preserved.
        if (center.y>=p.level().getMinBuildHeight()+8)
            y=Math.clamp(y,SilkTerrain.minY(layer,p.level().getMinBuildHeight())+3,
                    SilkTerrain.maxY(layer,p.level().getMaxBuildHeight())-3);
        // Large corrections after an inverse singularity must not turn into
        // a teleport or trigger a server movement correction.
        delta=new Vec3(delta.x,Math.clamp(y-feet.y,-3.5,3.5),delta.z);
        if (p.level().hasChunkAt(BlockPos.containing(feet.add(delta)))) p.move(MoverType.SELF,delta);
    }

    public static Vec3 glide(Vec3 velocity, Vec3 look, Vec3 gravity) {
        double g = gravity.length();
        // In near-zero gravity an arbitrary normalized "up" would flip on
        // crossing the balance point. Blend out aerodynamic banking there.
        Vec3 coast = velocity.lerp(look.scale(velocity.length()),0.035).scale(0.998);
        if (g<1e-7) return coast;
        Vec3 up = gravity.scale(-1/g);
        double pitch = look.dot(up);
        Vec3 flatLook = look.subtract(up.scale(pitch));
        double horizontal = flatLook.length();
        double forward = velocity.subtract(up.scale(velocity.dot(up))).length();
        Vec3 v = velocity.add(gravity.scale(1-0.75*horizontal*horizontal));
        if (horizontal>1e-6) {
            Vec3 direction = flatLook.scale(1/horizontal);
            double lift = Math.max(0,-v.dot(up))*0.1*horizontal*horizontal;
            double climb = Math.max(0,pitch)*forward*0.04;
            v = v.add(direction.scale(lift-climb)).add(up.scale(lift+3.2*climb));
            Vec3 flat = v.subtract(up.scale(v.dot(up)));
            v = v.add(direction.scale(forward).subtract(flat).scale(0.1));
        }
        v = v.scale(0.99).subtract(up.scale(0.01*v.dot(up)));
        double blend = Math.min(1,g/0.035);
        return coast.lerp(v,blend*blend*(3-2*blend));
    }
}
