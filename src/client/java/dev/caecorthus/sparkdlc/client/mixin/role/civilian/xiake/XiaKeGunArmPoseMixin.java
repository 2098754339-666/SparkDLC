package dev.caecorthus.sparkdlc.client.mixin.role.civilian.xiake;

import dev.caecorthus.sparkdlc.SparkDlcItems;
import dev.doctor4t.wathe.cca.PlayerMoodComponent;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Arm;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Third-person straight-arm gun hold for the Xia Ke's 仁之枪 ({@code sparkdlc:gun_of_benevolence}), copied from
 * {@code SaviorPistolArmPoseMixin}. Wathe applies this pose only to its {@code wathe:guns} tag, and the 仁之枪 must stay
 * out of that tag: Wathe's {@code wathe:gunshoot} receiver kills with any tagged item it is handed, and every other tag
 * consumer (pickup and drop rules, traits, roles) would treat this non-lethal gun as a real one. Same two TAIL injects
 * and Wathe's math; the shown main hand follows Wathe's psychosis substitution. Runs inside the Blind gate's arm wraps,
 * so blind viewers keep {@code EMPTY}.
 * 侠客「仁之枪」（{@code sparkdlc:gun_of_benevolence}）的第三人称平举持枪姿势，复制自 {@code SaviorPistolArmPoseMixin}。Wathe
 * 只对 {@code wathe:guns} 标签施加该姿势，而仁之枪必须留在该标签之外：Wathe 的 {@code wathe:gunshoot} 接收器会用任何带标签的
 * 物品直接击杀，其余标签使用方（拾取与掉落规则、词条、职业）也会把这把非致命枪当作真枪。同样两处 TAIL 注入与 Wathe 的计算；
 * 显示的主手遵循 Wathe 的精神错乱替换。位于盲人视图的手臂包裹之内，盲人观察者保持 {@code EMPTY}。
 */
@Mixin(BipedEntityModel.class)
public abstract class XiaKeGunArmPoseMixin<T extends LivingEntity> {
    @Shadow
    @Final
    public ModelPart leftArm;
    @Shadow
    @Final
    public ModelPart rightArm;
    @Shadow
    @Final
    public ModelPart head;

    @Inject(method = "positionRightArm(Lnet/minecraft/entity/LivingEntity;)V", at = @At("TAIL"))
    private void sparkdlc$holdBenevolenceGunRight(T entity, CallbackInfo ci) {
        if (sparkdlc$isHoldingBenevolenceGun(entity) && entity.getMainArm() == Arm.RIGHT) {
            sparkdlc$holdBenevolenceGun(this.rightArm, this.head, true);
        }
    }

    @Inject(method = "positionLeftArm(Lnet/minecraft/entity/LivingEntity;)V", at = @At("TAIL"))
    private void sparkdlc$holdBenevolenceGunLeft(T entity, CallbackInfo ci) {
        if (sparkdlc$isHoldingBenevolenceGun(entity) && entity.getMainArm() != Arm.RIGHT) {
            sparkdlc$holdBenevolenceGun(this.leftArm, this.head, false);
        }
    }

    /**
     * Main hand as the viewer sees it; cheap item check first, the viewer's mood component only for a real holder.
     * A hallucination never is this gun, so it can only hide it. / 观察者看到的主手；先做廉价的物品判断，只有真正持枪时才读取
     * 观察者的情绪组件。幻觉物品从不是这把枪，因此只会遮住它。
     */
    @Unique
    private boolean sparkdlc$isHoldingBenevolenceGun(T entity) {
        if (!entity.getMainHandStack().isOf(SparkDlcItems.gunOfBenevolence())) {
            return false;
        }
        MinecraftClient client = MinecraftClient.getInstance();
        if (!(entity instanceof PlayerEntity) || client.player == null) {
            return true;
        }
        ItemStack psychosis = PlayerMoodComponent.KEY.get(client.player).getPsychosisItems().get(entity.getUuid());
        return psychosis == null || psychosis.isOf(SparkDlcItems.gunOfBenevolence());
    }

    /** Wathe's straight-arm hold math, verbatim. / 与 Wathe 平举持枪完全相同的计算。 */
    @Unique
    private static void sparkdlc$holdBenevolenceGun(ModelPart arm, ModelPart head, boolean rightArmed) {
        arm.yaw = (rightArmed ? -0.3F : 0.3F) + head.yaw;
        arm.pitch = (-(float) Math.PI / 2F) + head.pitch + 0.1F;
    }
}
