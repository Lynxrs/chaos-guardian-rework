package fr.chaostemple.client;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;

/** Géométrie du Gardien, produite par art/model.py : modifier le script, pas ce fichier. */
final class GuardianGeometry {
    private GuardianGeometry() {}

    static LayerDefinition create() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(32, 144).addBox(-7F, -7F, -9F, 14F, 12F, 15F)
                .texOffs(0, 268).addBox(-5F, -3F, -17F, 10F, 6F, 9F)
                .texOffs(266, 270).addBox(-4F, -2F, -26F, 8F, 5F, 10F)
                .texOffs(268, 219).addBox(-6F, -9F, -7F, 12F, 4F, 14F)
                .texOffs(450, 282).addBox(-4F, -5F, -17F, 8F, 3F, 11F)
                .texOffs(38, 283).addBox(-3F, -4F, -27F, 6F, 3F, 11F)
                .texOffs(248, 379).addBox(-4F, 3F, -25F, 1F, 4F, 1F)
                .texOffs(252, 379).addBox(3F, 3F, -25F, 1F, 4F, 1F)
                .texOffs(324, 379).addBox(-4F, 3F, -21F, 1F, 2F, 1F)
                .texOffs(328, 379).addBox(3F, 3F, -21F, 1F, 2F, 1F)
                .texOffs(332, 379).addBox(-5F, 3F, -16F, 1F, 2F, 1F)
                .texOffs(336, 379).addBox(4F, 3F, -16F, 1F, 2F, 1F)
                .texOffs(340, 379).addBox(-2F, 3F, -25F, 1F, 2F, 1F)
                .texOffs(324, 382).addBox(1F, 3F, -25F, 1F, 2F, 1F),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0F, 0F));
        PartDefinition neck = root.addOrReplaceChild("neck", CubeListBuilder.create()
                .texOffs(436, 193).addBox(-4F, -4F, -6F, 8F, 8F, 12F)
                .texOffs(408, 282).addBox(-6F, -6F, -5F, 12F, 5F, 9F)
                .texOffs(158, 335).addBox(-3F, 3F, -5F, 6F, 2F, 9F)
                .texOffs(480, 605).addBox(-3F, -3F, -10F, 6F, 6F, 10F),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0F, 0F));
        PartDefinition tail = root.addOrReplaceChild("tail", CubeListBuilder.create()
                .texOffs(0, 195).addBox(-4F, -4F, -6F, 8F, 8F, 12F)
                .texOffs(120, 310).addBox(-5F, -6F, -5F, 10F, 4F, 9F)
                .texOffs(436, 335).addBox(-2F, 3F, -5F, 4F, 2F, 9F)
                .texOffs(354, 606).addBox(-3F, -3F, -10F, 6F, 6F, 10F),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0F, 0F));
        PartDefinition tail_tip = root.addOrReplaceChild("tail_tip", CubeListBuilder.create()
                .texOffs(240, 254).addBox(-2F, -2F, -10F, 4F, 4F, 12F),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0F, 0F));
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(90, 388).addBox(-17F, -1F, -14F, 34F, 27F, 24F)
                .texOffs(196, 439).addBox(-15F, 0F, 9F, 30F, 24F, 15F)
                .texOffs(74, 484).addBox(-12F, 2F, -23F, 24F, 20F, 11F)
                .texOffs(196, 478).addBox(-11F, -7F, -15F, 22F, 9F, 28F)
                .texOffs(296, 514).addBox(-6F, 25F, -13F, 12F, 3F, 26F),
                PartPose.offsetAndRotation(0F, 4F, 8F, 0F, 0F, 0F));
        PartDefinition loin = root.addOrReplaceChild("loin", CubeListBuilder.create()
                .texOffs(206, 388).addBox(-13F, -10F, -6F, 26F, 22F, 29F)
                .texOffs(372, 514).addBox(-8F, 11F, -3F, 16F, 3F, 24F),
                PartPose.offsetAndRotation(0F, 14F, 26F, 0F, 0F, 0F));
        PartDefinition pelvis = root.addOrReplaceChild("pelvis", CubeListBuilder.create()
                .texOffs(378, 435).addBox(-15F, -12F, -6F, 30F, 23F, 23F)
                .texOffs(64, 515).addBox(-11F, -9F, 15F, 22F, 17F, 9F)
                .texOffs(416, 587).addBox(-7F, 10F, -4F, 14F, 3F, 18F),
                PartPose.offsetAndRotation(0F, 14F, 44F, 0F, 0F, 0F));
        PartDefinition halo = root.addOrReplaceChild("halo", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0F, 14F, -15F, 0F, 0F, 0F));
        PartDefinition left_wing = root.addOrReplaceChild("left_wing", CubeListBuilder.create()
                .texOffs(306, 180).addBox(-3F, -5F, -5F, 20F, 10F, 10F)
                .texOffs(66, 323).addBox(15F, -3F, -3F, 42F, 6F, 6F)
                .texOffs(42, 251).addBox(2F, -7F, -6F, 24F, 4F, 12F)
                .texOffs(296, 335).addBox(28F, -5F, -4F, 20F, 3F, 8F)
                .texOffs(128, 0).addBox(0F, 0F, 2F, 56F, 0F, 60F),
                PartPose.offsetAndRotation(18F, 0F, 3F, 0F, 0F, 0F));
        PartDefinition right_wing = root.addOrReplaceChild("right_wing", CubeListBuilder.create().mirror()
                .texOffs(306, 180).addBox(-17F, -5F, -5F, 20F, 10F, 10F)
                .texOffs(66, 323).addBox(-57F, -3F, -3F, 42F, 6F, 6F)
                .texOffs(42, 251).addBox(-26F, -7F, -6F, 24F, 4F, 12F)
                .texOffs(296, 335).addBox(-48F, -5F, -4F, 20F, 3F, 8F)
                .texOffs(128, 0).addBox(-56F, 0F, 2F, 56F, 0F, 60F),
                PartPose.offsetAndRotation(-18F, 0F, 3F, 0F, 0F, 0F));
        PartDefinition left_shoulder = root.addOrReplaceChild("left_shoulder", CubeListBuilder.create()
                .texOffs(378, 388).addBox(-7F, -9F, -9F, 16F, 27F, 20F)
                .texOffs(0, 588).addBox(-4F, -12F, -6F, 10F, 7F, 14F),
                PartPose.offsetAndRotation(17F, 13F, -2F, 0F, 0F, 0F));
        PartDefinition right_shoulder = root.addOrReplaceChild("right_shoulder", CubeListBuilder.create().mirror()
                .texOffs(378, 388).addBox(-9F, -9F, -9F, 16F, 27F, 20F)
                .texOffs(0, 588).addBox(-6F, -12F, -6F, 10F, 7F, 14F),
                PartPose.offsetAndRotation(-17F, 13F, -2F, 0F, 0F, 0F));
        PartDefinition left_front_leg = root.addOrReplaceChild("left_front_leg", CubeListBuilder.create()
                .texOffs(316, 388).addBox(-8F, -6F, -7F, 16F, 33F, 15F)
                .texOffs(452, 514).addBox(-9F, 3F, -9F, 18F, 17F, 10F),
                PartPose.offsetAndRotation(20F, 20F, -2F, 0F, 0F, 0F));
        PartDefinition right_front_leg = root.addOrReplaceChild("right_front_leg", CubeListBuilder.create().mirror()
                .texOffs(316, 388).addBox(-8F, -6F, -7F, 16F, 33F, 15F)
                .texOffs(452, 514).addBox(-9F, 3F, -9F, 18F, 17F, 10F),
                PartPose.offsetAndRotation(-20F, 20F, -2F, 0F, 0F, 0F));
        PartDefinition left_hind_leg = root.addOrReplaceChild("left_hind_leg", CubeListBuilder.create()
                .texOffs(0, 388).addBox(-9F, -10F, -12F, 19F, 29F, 26F)
                .texOffs(450, 481).addBox(-7F, 16F, -8F, 14F, 18F, 15F)
                .texOffs(140, 439).addBox(6F, -9F, -11F, 6F, 22F, 22F)
                .texOffs(354, 566).addBox(-6F, -12F, -8F, 14F, 5F, 17F),
                PartPose.offsetAndRotation(17F, 18F, 51F, 0F, 0F, 0F));
        PartDefinition right_hind_leg = root.addOrReplaceChild("right_hind_leg", CubeListBuilder.create().mirror()
                .texOffs(0, 388).addBox(-10F, -10F, -12F, 19F, 29F, 26F)
                .texOffs(450, 481).addBox(-7F, 16F, -8F, 14F, 18F, 15F)
                .texOffs(140, 439).addBox(-12F, -9F, -11F, 6F, 22F, 22F)
                .texOffs(354, 566).addBox(-8F, -12F, -8F, 14F, 5F, 17F),
                PartPose.offsetAndRotation(-17F, 18F, 51F, 0F, 0F, 0F));
        head.addOrReplaceChild("gem", CubeListBuilder.create()
                .texOffs(462, 335).addBox(-3F, -3F, -3F, 6F, 6F, 5F),
                PartPose.offsetAndRotation(0F, -9F, -6F, 0F, 0F, 0.785F));
        PartDefinition jaw = head.addOrReplaceChild("jaw", CubeListBuilder.create()
                .texOffs(256, 173).addBox(-3F, 0F, -17F, 6F, 3F, 19F)
                .texOffs(262, 299).addBox(-4F, 2F, -14F, 8F, 2F, 11F)
                .texOffs(328, 382).addBox(-3F, -2F, -16F, 1F, 2F, 1F)
                .texOffs(332, 382).addBox(2F, -2F, -16F, 1F, 2F, 1F)
                .texOffs(336, 382).addBox(-3F, -2F, -11F, 1F, 2F, 1F)
                .texOffs(340, 382).addBox(2F, -2F, -11F, 1F, 2F, 1F)
                .texOffs(462, 356).addBox(-1F, 3F, -16F, 2F, 5F, 3F),
                PartPose.offsetAndRotation(0F, 4F, -8F, 0F, 0F, 0F));
        head.addOrReplaceChild("left_brow", CubeListBuilder.create()
                .texOffs(376, 233).addBox(-1F, -2F, -5F, 5F, 3F, 14F),
                PartPose.offsetAndRotation(4F, -6F, -8F, 0.12F, 0.12F, 0.28F));
        head.addOrReplaceChild("right_brow", CubeListBuilder.create().mirror()
                .texOffs(376, 233).addBox(-4F, -2F, -5F, 5F, 3F, 14F),
                PartPose.offsetAndRotation(-4F, -6F, -8F, 0.12F, -0.12F, -0.28F));
        head.addOrReplaceChild("left_eye", CubeListBuilder.create()
                .texOffs(188, 348).addBox(0F, -1F, 0F, 3F, 3F, 6F),
                PartPose.offsetAndRotation(5F, -3F, -10F, 0F, 0.25F, 0.3F));
        head.addOrReplaceChild("right_eye", CubeListBuilder.create().mirror()
                .texOffs(188, 348).addBox(-3F, -1F, 0F, 3F, 3F, 6F),
                PartPose.offsetAndRotation(-5F, -3F, -10F, 0F, -0.25F, -0.3F));
        head.addOrReplaceChild("nose_horn", CubeListBuilder.create()
                .texOffs(284, 346).addBox(-1F, -1F, 0F, 2F, 2F, 8F),
                PartPose.offsetAndRotation(0F, -4F, -23F, 0.9F, 0F, 0F));
        head.addOrReplaceChild("left_cheek", CubeListBuilder.create()
                .texOffs(328, 200).addBox(-1F, -3F, -5F, 3F, 9F, 10F)
                .texOffs(468, 323).addBox(0F, 1F, 4F, 2F, 3F, 9F),
                PartPose.offsetAndRotation(7F, 0F, 0F, 0F, 0.35F, 0.1F));
        head.addOrReplaceChild("right_cheek", CubeListBuilder.create().mirror()
                .texOffs(328, 200).addBox(-2F, -3F, -5F, 3F, 9F, 10F)
                .texOffs(468, 323).addBox(-2F, 1F, 4F, 2F, 3F, 9F),
                PartPose.offsetAndRotation(-7F, 0F, 0F, 0F, -0.35F, -0.1F));
        PartDefinition left_horn = head.addOrReplaceChild("left_horn", CubeListBuilder.create()
                .texOffs(394, 195).addBox(-3F, -3F, 0F, 6F, 6F, 13F),
                PartPose.offsetAndRotation(4F, -7F, 3F, 0.45F, 0.42F, 0F));
        PartDefinition right_horn = head.addOrReplaceChild("right_horn", CubeListBuilder.create().mirror()
                .texOffs(394, 195).addBox(-3F, -3F, 0F, 6F, 6F, 13F),
                PartPose.offsetAndRotation(-4F, -7F, 3F, 0.45F, -0.42F, 0F));
        PartDefinition left_tusk = head.addOrReplaceChild("left_tusk", CubeListBuilder.create()
                .texOffs(366, 310).addBox(-2F, -2F, 0F, 4F, 4F, 9F),
                PartPose.offsetAndRotation(7F, 2F, 3F, -0.12F, 0.75F, 0F));
        PartDefinition right_tusk = head.addOrReplaceChild("right_tusk", CubeListBuilder.create().mirror()
                .texOffs(366, 310).addBox(-2F, -2F, 0F, 4F, 4F, 9F),
                PartPose.offsetAndRotation(-7F, 2F, 3F, -0.12F, -0.75F, 0F));
        neck.addOrReplaceChild("neck_blade", CubeListBuilder.create()
                .texOffs(154, 283).addBox(-1F, -9F, -1F, 2F, 9F, 5F),
                PartPose.offsetAndRotation(0F, -5F, -2F, -0.45F, 0F, 0F));
        tail.addOrReplaceChild("tail_blade", CubeListBuilder.create()
                .texOffs(40, 323).addBox(-1F, -8F, -2F, 2F, 8F, 5F),
                PartPose.offsetAndRotation(0F, -5F, -1F, 0.5F, 0F, 0F));
        tail_tip.addOrReplaceChild("tail_crystal", CubeListBuilder.create()
                .texOffs(228, 120).addBox(-2F, -2F, -26F, 4F, 4F, 24F),
                PartPose.offsetAndRotation(0F, 0F, -6F, 0F, 0F, 0.785F));
        tail_tip.addOrReplaceChild("left_tail_fin", CubeListBuilder.create()
                .texOffs(412, 144).addBox(0F, -1F, -24F, 2F, 3F, 24F),
                PartPose.offsetAndRotation(1F, 0F, -8F, 0F, 0.42F, 0F));
        tail_tip.addOrReplaceChild("right_tail_fin", CubeListBuilder.create().mirror()
                .texOffs(412, 144).addBox(-2F, -1F, -24F, 2F, 3F, 24F),
                PartPose.offsetAndRotation(-1F, 0F, -8F, 0F, -0.42F, 0F));
        tail_tip.addOrReplaceChild("tail_fin_up", CubeListBuilder.create()
                .texOffs(464, 144).addBox(-1F, -2F, -22F, 2F, 3F, 22F),
                PartPose.offsetAndRotation(0F, -1F, -8F, 0.42F, 0F, 0F));
        PartDefinition core = body.addOrReplaceChild("core", CubeListBuilder.create()
                .texOffs(40, 195).addBox(-5F, -5F, -5F, 10F, 10F, 10F),
                PartPose.offsetAndRotation(0F, 32F, 0F, 0.6F, 0.785F, 0F));
        halo.addOrReplaceChild("shard0", CubeListBuilder.create()
                .texOffs(94, 297).addBox(-8F, -3F, -3F, 15F, 7F, 6F)
                .texOffs(274, 348).addBox(-1F, -9F, -1F, 2F, 6F, 3F),
                PartPose.offsetAndRotation(0F, -37F, 0F, 0F, 0F, 0F));
        halo.addOrReplaceChild("shard1", CubeListBuilder.create()
                .texOffs(158, 310).addBox(-7F, -3F, -3F, 13F, 7F, 6F)
                .texOffs(36, 356).addBox(-1F, -9F, -1F, 2F, 6F, 3F),
                PartPose.offsetAndRotation(23.7831F, -28.3436F, 0F, 0F, 0F, 0.6981F));
        halo.addOrReplaceChild("shard2", CubeListBuilder.create()
                .texOffs(136, 297).addBox(-8F, -3F, -3F, 15F, 7F, 6F)
                .texOffs(46, 356).addBox(-1F, -9F, -1F, 2F, 6F, 3F),
                PartPose.offsetAndRotation(36.4379F, -6.425F, 0F, 0F, 0F, 1.3963F));
        halo.addOrReplaceChild("shard3", CubeListBuilder.create()
                .texOffs(336, 310).addBox(-5F, -3F, -3F, 9F, 7F, 6F)
                .texOffs(56, 356).addBox(-1F, -9F, -1F, 2F, 6F, 3F),
                PartPose.offsetAndRotation(32.0429F, 18.5F, 0F, 0F, 0F, 2.0944F));
        halo.addOrReplaceChild("shard4", CubeListBuilder.create()
                .texOffs(178, 297).addBox(-8F, -3F, -3F, 15F, 7F, 6F)
                .texOffs(66, 356).addBox(-1F, -9F, -1F, 2F, 6F, 3F),
                PartPose.offsetAndRotation(12.6547F, 34.7686F, 0F, 0F, 0F, 2.7925F));
        halo.addOrReplaceChild("shard5", CubeListBuilder.create()
                .texOffs(0, 310).addBox(-7F, -3F, -3F, 14F, 7F, 6F)
                .texOffs(76, 356).addBox(-1F, -9F, -1F, 2F, 6F, 3F),
                PartPose.offsetAndRotation(-12.6547F, 34.7686F, 0F, 0F, 0F, 3.4907F));
        halo.addOrReplaceChild("shard6", CubeListBuilder.create()
                .texOffs(392, 310).addBox(-4F, -3F, -3F, 7F, 7F, 6F)
                .texOffs(86, 356).addBox(-1F, -9F, -1F, 2F, 6F, 3F),
                PartPose.offsetAndRotation(-32.0429F, 18.5F, 0F, 0F, 0F, 4.1888F));
        halo.addOrReplaceChild("shard7", CubeListBuilder.create()
                .texOffs(300, 297).addBox(-8F, -3F, -3F, 15F, 7F, 6F)
                .texOffs(96, 356).addBox(-1F, -9F, -1F, 2F, 6F, 3F),
                PartPose.offsetAndRotation(-36.4379F, -6.425F, 0F, 0F, 0F, 4.8869F));
        halo.addOrReplaceChild("shard8", CubeListBuilder.create()
                .texOffs(300, 310).addBox(-6F, -3F, -3F, 12F, 7F, 6F)
                .texOffs(106, 356).addBox(-1F, -9F, -1F, 2F, 6F, 3F),
                PartPose.offsetAndRotation(-23.7831F, -28.3436F, 0F, 0F, 0F, 5.5851F));
        left_wing.addOrReplaceChild("left_wing_spur", CubeListBuilder.create()
                .texOffs(0, 233).addBox(-2F, -2F, 0F, 4F, 4F, 14F),
                PartPose.offsetAndRotation(54F, -1F, -3F, 0.5F, 2.9F, 0F));
        right_wing.addOrReplaceChild("right_wing_spur", CubeListBuilder.create().mirror()
                .texOffs(0, 233).addBox(-2F, -2F, 0F, 4F, 4F, 14F),
                PartPose.offsetAndRotation(-54F, -1F, -3F, 0.5F, -2.9F, 0F));
        left_wing.addOrReplaceChild("left_wing_spike", CubeListBuilder.create()
                .texOffs(418, 310).addBox(-1F, -1F, 0F, 3F, 3F, 10F),
                PartPose.offsetAndRotation(30F, -2F, -3F, 0.35F, 2.7F, 0F));
        right_wing.addOrReplaceChild("right_wing_spike", CubeListBuilder.create().mirror()
                .texOffs(418, 310).addBox(-2F, -1F, 0F, 3F, 3F, 10F),
                PartPose.offsetAndRotation(-30F, -2F, -3F, 0.35F, -2.7F, 0F));
        left_wing.addOrReplaceChild("left_wing_finger", CubeListBuilder.create()
                .texOffs(360, 58).addBox(-1F, -1F, 2F, 2F, 2F, 50F),
                PartPose.offsetAndRotation(28F, 0F, 0F, 0F, 0F, 0F));
        right_wing.addOrReplaceChild("right_wing_finger", CubeListBuilder.create().mirror()
                .texOffs(360, 58).addBox(-1F, -1F, 2F, 2F, 2F, 50F),
                PartPose.offsetAndRotation(-28F, 0F, 0F, 0F, 0F, 0F));
        PartDefinition left_wing_tip = left_wing.addOrReplaceChild("left_wing_tip", CubeListBuilder.create()
                .texOffs(300, 323).addBox(-2F, -3F, -3F, 24F, 6F, 6F)
                .texOffs(284, 356).addBox(20F, -2F, -2F, 38F, 4F, 4F)
                .texOffs(128, 60).addBox(0F, 0F, 2F, 56F, 0F, 60F)
                .texOffs(360, 0).addBox(-1F, -1F, 2F, 2F, 2F, 56F),
                PartPose.offsetAndRotation(56F, 0F, 0F, 0F, 0F, 0F));
        PartDefinition right_wing_tip = right_wing.addOrReplaceChild("right_wing_tip", CubeListBuilder.create().mirror()
                .texOffs(300, 323).addBox(-22F, -3F, -3F, 24F, 6F, 6F)
                .texOffs(284, 356).addBox(-58F, -2F, -2F, 38F, 4F, 4F)
                .texOffs(128, 60).addBox(-56F, 0F, 2F, 56F, 0F, 60F)
                .texOffs(360, 0).addBox(-1F, -1F, 2F, 2F, 2F, 56F),
                PartPose.offsetAndRotation(-56F, 0F, 0F, 0F, 0F, 0F));
        body.addOrReplaceChild("cx0", CubeListBuilder.create()
                .texOffs(410, 250).addBox(-2F, -13F, -2F, 4F, 13F, 4F)
                .texOffs(144, 267).addBox(-1.5F, -26F, -1.5F, 3F, 13F, 3F)
                .texOffs(504, 296).addBox(-0.5F, -39F, -0.5F, 1F, 13F, 1F),
                PartPose.offsetAndRotation(-5.5934F, -3.3049F, -12F, -0.2704F, 0F, -0.3646F));
        body.addOrReplaceChild("cx1", CubeListBuilder.create()
                .texOffs(272, 312).addBox(-2.5F, -8F, -2.5F, 5F, 8F, 5F)
                .texOffs(260, 337).addBox(-1.5F, -16F, -1.5F, 3F, 8F, 3F)
                .texOffs(448, 346).addBox(-1F, -24F, -1F, 2F, 8F, 2F),
                PartPose.offsetAndRotation(3.9582F, -4.9097F, -7.9F, -0.1663F, 0F, 0.7444F));
        body.addOrReplaceChild("cx2", CubeListBuilder.create()
                .texOffs(0, 323).addBox(-2.5F, -8F, -2.5F, 5F, 8F, 5F)
                .texOffs(272, 337).addBox(-1.5F, -16F, -1.5F, 3F, 8F, 3F)
                .texOffs(456, 346).addBox(-1F, -24F, -1F, 2F, 8F, 2F),
                PartPose.offsetAndRotation(10.9207F, -5.1682F, -3.8F, -0.4961F, 0F, 0.5755F));
        body.addOrReplaceChild("cx3", CubeListBuilder.create()
                .texOffs(486, 231).addBox(-2.5F, -13F, -2.5F, 5F, 13F, 5F)
                .texOffs(156, 267).addBox(-1.5F, -26F, -1.5F, 3F, 13F, 3F)
                .texOffs(502, 266).addBox(-1F, -39F, -1F, 2F, 13F, 2F),
                PartPose.offsetAndRotation(1.9052F, -6.9621F, 0.3F, -0.7351F, 0F, 0.5212F));
        body.addOrReplaceChild("cx4", CubeListBuilder.create()
                .texOffs(248, 312).addBox(-3F, -7F, -3F, 6F, 7F, 6F)
                .texOffs(228, 337).addBox(-2F, -14F, -2F, 4F, 7F, 4F)
                .texOffs(116, 356).addBox(-1F, -21F, -1F, 2F, 7F, 2F),
                PartPose.offsetAndRotation(9.3303F, -3.2006F, 4.4F, -0.739F, 0F, 0.1626F));
        body.addOrReplaceChild("cx5", CubeListBuilder.create()
                .texOffs(302, 282).addBox(-3.5F, -8F, -3.5F, 7F, 8F, 7F)
                .texOffs(20, 323).addBox(-2.5F, -16F, -2.5F, 5F, 8F, 5F)
                .texOffs(464, 346).addBox(-1F, -24F, -1F, 2F, 8F, 2F),
                PartPose.offsetAndRotation(2.592F, -6.6507F, 8.5F, -0.6814F, 0F, 0.6496F));
        body.addOrReplaceChild("cx6", CubeListBuilder.create()
                .texOffs(366, 195).addBox(-3.5F, -13F, -3.5F, 7F, 13F, 7F)
                .texOffs(356, 233).addBox(-2.5F, -26F, -2.5F, 5F, 13F, 5F)
                .texOffs(502, 281).addBox(-1F, -39F, -1F, 2F, 13F, 2F),
                PartPose.offsetAndRotation(2.3248F, -5.4076F, 12.6F, -0.3372F, 0F, 0.7658F));
        loin.addOrReplaceChild("cx7", CubeListBuilder.create()
                .texOffs(484, 335).addBox(-2.5F, -6F, -2.5F, 5F, 6F, 5F)
                .texOffs(144, 347).addBox(-1.5F, -12F, -1.5F, 3F, 6F, 3F)
                .texOffs(408, 364).addBox(-1F, -18F, -1F, 2F, 6F, 2F),
                PartPose.offsetAndRotation(7.7215F, -10.5148F, 0.7F, -0.6065F, 0F, 0.9278F));
        loin.addOrReplaceChild("cx8", CubeListBuilder.create()
                .texOffs(72, 283).addBox(-3.5F, -7F, -3.5F, 7F, 7F, 7F)
                .texOffs(236, 325).addBox(-2.5F, -14F, -2.5F, 5F, 7F, 5F)
                .texOffs(124, 356).addBox(-1F, -21F, -1F, 2F, 7F, 2F),
                PartPose.offsetAndRotation(-13.3472F, -8.7574F, 4.8F, -0.2412F, 0F, -0.3545F));
        loin.addOrReplaceChild("cx9", CubeListBuilder.create()
                .texOffs(102, 267).addBox(-3F, -10F, -3F, 6F, 10F, 6F)
                .texOffs(284, 285).addBox(-2F, -20F, -2F, 4F, 10F, 4F)
                .texOffs(134, 335).addBox(-1F, -30F, -1F, 2F, 10F, 2F),
                PartPose.offsetAndRotation(2.0453F, -9.9333F, 8.9F, -0.7603F, 0F, 0.3594F));
        pelvis.addOrReplaceChild("cx10", CubeListBuilder.create()
                .texOffs(0, 336).addBox(-2.5F, -6F, -2.5F, 5F, 6F, 5F)
                .texOffs(238, 348).addBox(-1.5F, -12F, -1.5F, 3F, 6F, 3F)
                .texOffs(416, 364).addBox(-1F, -18F, -1F, 2F, 6F, 2F),
                PartPose.offsetAndRotation(-12.0259F, -10.5332F, -3F, -0.8083F, 0F, -0.4581F));
        pelvis.addOrReplaceChild("cx11", CubeListBuilder.create()
                .texOffs(100, 283).addBox(-3.5F, -7F, -3.5F, 7F, 7F, 7F)
                .texOffs(256, 325).addBox(-2.5F, -14F, -2.5F, 5F, 7F, 5F)
                .texOffs(132, 356).addBox(-1F, -21F, -1F, 2F, 7F, 2F),
                PartPose.offsetAndRotation(-11.4111F, -11.5952F, 1.1F, -0.5623F, 0F, -0.604F));
        pelvis.addOrReplaceChild("cx12", CubeListBuilder.create()
                .texOffs(356, 282).addBox(-2.5F, -10F, -2.5F, 5F, 10F, 5F)
                .texOffs(54, 323).addBox(-1.5F, -20F, -1.5F, 3F, 10F, 3F)
                .texOffs(142, 335).addBox(-1F, -30F, -1F, 2F, 10F, 2F),
                PartPose.offsetAndRotation(-2.4516F, -9.0345F, 5.2F, -0.8502F, 0F, -0.8014F));
        pelvis.addOrReplaceChild("cx13", CubeListBuilder.create()
                .texOffs(444, 323).addBox(-3F, -6F, -3F, 6F, 6F, 6F)
                .texOffs(324, 346).addBox(-2F, -12F, -2F, 4F, 6F, 4F)
                .texOffs(424, 364).addBox(-1F, -18F, -1F, 2F, 6F, 2F),
                PartPose.offsetAndRotation(6.3778F, -9.5795F, 9.3F, -0.2331F, 0F, 0.4906F));
        pelvis.addOrReplaceChild("cx14", CubeListBuilder.create()
                .texOffs(20, 336).addBox(-2.5F, -6F, -2.5F, 5F, 6F, 5F)
                .texOffs(250, 348).addBox(-1.5F, -12F, -1.5F, 3F, 6F, 3F)
                .texOffs(432, 364).addBox(-1F, -18F, -1F, 2F, 6F, 2F),
                PartPose.offsetAndRotation(2.6056F, -8.9921F, 13.4F, -0.7655F, 0F, 0.2516F));
        body.addOrReplaceChild("cf0", CubeListBuilder.create()
                .texOffs(124, 347).addBox(-2.5F, -4F, -2.5F, 5F, 4F, 5F)
                .texOffs(216, 365).addBox(-1.5F, -8F, -1.5F, 3F, 4F, 3F)
                .texOffs(464, 372).addBox(-1F, -12F, -1F, 2F, 4F, 2F),
                PartPose.offsetAndRotation(-16.5F, 13.5611F, -10F, 0.3527F, 0F, -1.7454F));
        body.addOrReplaceChild("cf1", CubeListBuilder.create()
                .texOffs(40, 336).addBox(-2.5F, -6F, -2.5F, 5F, 6F, 5F)
                .texOffs(262, 348).addBox(-1.5F, -12F, -1.5F, 3F, 6F, 3F)
                .texOffs(440, 364).addBox(-1F, -18F, -1F, 2F, 6F, 2F),
                PartPose.offsetAndRotation(16.5F, 12.1391F, 0F, 0.322F, 0F, 1.7853F));
        body.addOrReplaceChild("cf2", CubeListBuilder.create()
                .texOffs(188, 337).addBox(-2.5F, -6F, -2.5F, 5F, 6F, 5F)
                .texOffs(472, 355).addBox(-1.5F, -12F, -1.5F, 3F, 6F, 3F)
                .texOffs(448, 364).addBox(-1F, -18F, -1F, 2F, 6F, 2F),
                PartPose.offsetAndRotation(-16.5F, 10.3044F, 10F, 0.3298F, 0F, -1.3875F));
        loin.addOrReplaceChild("cf3", CubeListBuilder.create()
                .texOffs(430, 356).addBox(-2F, -4F, -2F, 4F, 4F, 4F)
                .texOffs(228, 365).addBox(-1.5F, -8F, -1.5F, 3F, 4F, 3F)
                .texOffs(256, 379).addBox(-0.5F, -12F, -0.5F, 1F, 4F, 1F),
                PartPose.offsetAndRotation(13F, 2.018F, 4F, 0.151F, 0F, 1.6845F));
        pelvis.addOrReplaceChild("cf4", CubeListBuilder.create()
                .texOffs(390, 356).addBox(-2.5F, -3F, -2.5F, 5F, 3F, 5F)
                .texOffs(344, 372).addBox(-1.5F, -6F, -1.5F, 3F, 3F, 3F)
                .texOffs(192, 379).addBox(-1F, -9F, -1F, 2F, 3F, 2F),
                PartPose.offsetAndRotation(-15F, 1.7246F, -2F, 0.0902F, 0F, -1.3964F));
        pelvis.addOrReplaceChild("cf5", CubeListBuilder.create()
                .texOffs(304, 346).addBox(-2.5F, -5F, -2.5F, 5F, 5F, 5F)
                .texOffs(204, 357).addBox(-1.5F, -10F, -1.5F, 3F, 5F, 3F)
                .texOffs(228, 372).addBox(-1F, -15F, -1F, 2F, 5F, 2F),
                PartPose.offsetAndRotation(15F, -0.3417F, 8F, 0.1261F, 0F, 1.5659F));
        body.addOrReplaceChild("cc0", CubeListBuilder.create()
                .texOffs(240, 365).addBox(-1.5F, -4F, -1.5F, 3F, 4F, 3F)
                .texOffs(440, 378).addBox(-1F, -8F, -1F, 2F, 4F, 2F)
                .texOffs(260, 379).addBox(-0.5F, -12F, -0.5F, 1F, 4F, 1F),
                PartPose.offsetAndRotation(0F, 23F, -13F, 1.4F, 0F, 0F));
        body.addOrReplaceChild("cc1", CubeListBuilder.create()
                .texOffs(252, 365).addBox(-1.5F, -4F, -1.5F, 3F, 4F, 3F)
                .texOffs(448, 378).addBox(-1F, -8F, -1F, 2F, 4F, 2F)
                .texOffs(264, 379).addBox(-0.5F, -12F, -0.5F, 1F, 4F, 1F),
                PartPose.offsetAndRotation(5.5923F, 24.1698F, -13F, 1.1543F, 0F, 0.6981F));
        body.addOrReplaceChild("cc2", CubeListBuilder.create()
                .texOffs(264, 365).addBox(-1.5F, -4F, -1.5F, 3F, 4F, 3F)
                .texOffs(456, 378).addBox(-1F, -8F, -1F, 2F, 4F, 2F)
                .texOffs(268, 379).addBox(-0.5F, -12F, -0.5F, 1F, 4F, 1F),
                PartPose.offsetAndRotation(8.5678F, 27.1318F, -13F, 0.5323F, 0F, 1.3963F));
        body.addOrReplaceChild("cc3", CubeListBuilder.create()
                .texOffs(472, 371).addBox(-1.5F, -4F, -1.5F, 3F, 4F, 3F)
                .texOffs(464, 378).addBox(-1F, -8F, -1F, 2F, 4F, 2F)
                .texOffs(272, 379).addBox(-0.5F, -12F, -0.5F, 1F, 4F, 1F),
                PartPose.offsetAndRotation(7.5344F, 30.5F, -13F, -0.175F, 0F, 2.0944F));
        body.addOrReplaceChild("cc4", CubeListBuilder.create()
                .texOffs(216, 357).addBox(-1.5F, -5F, -1.5F, 3F, 5F, 3F)
                .texOffs(236, 372).addBox(-1F, -10F, -1F, 2F, 5F, 2F)
                .texOffs(88, 379).addBox(-0.5F, -15F, -0.5F, 1F, 5F, 1F),
                PartPose.offsetAndRotation(2.9756F, 32.6985F, -13F, -0.6367F, 0F, 2.7925F));
        body.addOrReplaceChild("cc5", CubeListBuilder.create()
                .texOffs(484, 355).addBox(-1.5F, -6F, -1.5F, 3F, 6F, 3F)
                .texOffs(456, 364).addBox(-1F, -12F, -1F, 2F, 6F, 2F)
                .texOffs(508, 370).addBox(-0.5F, -18F, -0.5F, 1F, 6F, 1F),
                PartPose.offsetAndRotation(-2.9756F, 32.6985F, -13F, -0.6367F, 0F, 3.4907F));
        body.addOrReplaceChild("cc6", CubeListBuilder.create()
                .texOffs(228, 357).addBox(-1.5F, -5F, -1.5F, 3F, 5F, 3F)
                .texOffs(244, 372).addBox(-1F, -10F, -1F, 2F, 5F, 2F)
                .texOffs(92, 379).addBox(-0.5F, -15F, -0.5F, 1F, 5F, 1F),
                PartPose.offsetAndRotation(-7.5344F, 30.5F, -13F, -0.175F, 0F, 4.1888F));
        body.addOrReplaceChild("cc7", CubeListBuilder.create()
                .texOffs(240, 357).addBox(-1.5F, -5F, -1.5F, 3F, 5F, 3F)
                .texOffs(252, 372).addBox(-1F, -10F, -1F, 2F, 5F, 2F)
                .texOffs(96, 379).addBox(-0.5F, -15F, -0.5F, 1F, 5F, 1F),
                PartPose.offsetAndRotation(-8.5678F, 27.1318F, -13F, 0.5323F, 0F, 4.8869F));
        body.addOrReplaceChild("cc8", CubeListBuilder.create()
                .texOffs(484, 371).addBox(-1.5F, -4F, -1.5F, 3F, 4F, 3F)
                .texOffs(472, 378).addBox(-1F, -8F, -1F, 2F, 4F, 2F)
                .texOffs(276, 379).addBox(-0.5F, -12F, -0.5F, 1F, 4F, 1F),
                PartPose.offsetAndRotation(-5.5923F, 24.1698F, -13F, 1.1543F, 0F, 5.5851F));
        body.addOrReplaceChild("fl0", CubeListBuilder.create()
                .texOffs(168, 267).addBox(-7F, -1F, -6F, 14F, 3F, 12F)
                .texOffs(472, 346).addBox(-5F, 2F, -4F, 10F, 1F, 8F)
                .texOffs(496, 371).addBox(-1F, -5F, -1F, 3F, 4F, 3F),
                PartPose.offsetAndRotation(-24.7101F, -12.5969F, -14F, -0.3398F, -0.3762F, -0.7279F));
        body.addOrReplaceChild("fl1", CubeListBuilder.create()
                .texOffs(114, 251).addBox(-5F, -1F, -6.5F, 10F, 3F, 13F)
                .texOffs(158, 346).addBox(-3F, 2F, -4.5F, 6F, 1F, 9F)
                .texOffs(0, 372).addBox(-1F, -5F, -1F, 3F, 4F, 3F),
                PartPose.offsetAndRotation(22.1121F, -16.3788F, -9.4F, -0.2197F, 0.0566F, 0.576F));
        body.addOrReplaceChild("fl2", CubeListBuilder.create()
                .texOffs(320, 267).addBox(-7F, -1F, -6F, 14F, 3F, 12F)
                .texOffs(0, 347).addBox(-5F, 2F, -4F, 10F, 1F, 8F)
                .texOffs(12, 372).addBox(-1F, -5F, -1F, 3F, 4F, 3F),
                PartPose.offsetAndRotation(-21.4991F, -13.8958F, -4.8F, -0.2661F, -0.2253F, -0.6234F));
        body.addOrReplaceChild("fl3", CubeListBuilder.create()
                .texOffs(40, 310).addBox(-5F, -1F, -5F, 10F, 3F, 10F)
                .texOffs(82, 365).addBox(-3F, 2F, -3F, 6F, 1F, 6F)
                .texOffs(24, 372).addBox(-1F, -5F, -1F, 3F, 4F, 3F),
                PartPose.offsetAndRotation(11.3397F, -19.4379F, -0.2F, 0.2089F, 0.4623F, 0.2819F));
        body.addOrReplaceChild("fl4", CubeListBuilder.create()
                .texOffs(342, 297).addBox(-5.5F, -1F, -5F, 11F, 3F, 10F)
                .texOffs(30, 365).addBox(-3.5F, 2F, -3F, 7F, 1F, 6F)
                .texOffs(36, 372).addBox(-1F, -5F, -1F, 3F, 4F, 3F),
                PartPose.offsetAndRotation(-32.0781F, -10.9793F, 4.4F, 0.2627F, 0.2048F, -0.9083F));
        body.addOrReplaceChild("fl5", CubeListBuilder.create()
                .texOffs(372, 267).addBox(-6.5F, -1F, -6F, 13F, 3F, 12F)
                .texOffs(36, 347).addBox(-4.5F, 2F, -4F, 9F, 1F, 8F)
                .texOffs(48, 372).addBox(-1F, -5F, -1F, 3F, 4F, 3F),
                PartPose.offsetAndRotation(27.4441F, -12.4772F, 9F, 0.1666F, 0.063F, 0.7839F));
        body.addOrReplaceChild("fl6", CubeListBuilder.create()
                .texOffs(352, 335).addBox(-6.5F, -1F, -4F, 13F, 3F, 8F)
                .texOffs(140, 379).addBox(-4.5F, 2F, -2F, 9F, 1F, 4F)
                .texOffs(60, 372).addBox(-1F, -5F, -1F, 3F, 4F, 3F),
                PartPose.offsetAndRotation(-31.188F, -10.8288F, 13.6F, 0.0242F, 0.3981F, -0.8995F));
        loin.addOrReplaceChild("fl7", CubeListBuilder.create()
                .texOffs(220, 270).addBox(-5.5F, -1F, -6F, 11F, 3F, 12F)
                .texOffs(70, 347).addBox(-3.5F, 2F, -4F, 7F, 1F, 8F)
                .texOffs(72, 372).addBox(-1F, -5F, -1F, 3F, 4F, 3F),
                PartPose.offsetAndRotation(27.3865F, -11.3984F, 2.2F, 0.358F, -0.3659F, 1.2527F));
        loin.addOrReplaceChild("fl8", CubeListBuilder.create()
                .texOffs(220, 299).addBox(-5.5F, -1F, -5F, 11F, 3F, 10F)
                .texOffs(56, 365).addBox(-3.5F, 2F, -3F, 7F, 1F, 6F)
                .texOffs(84, 372).addBox(-1F, -5F, -1F, 3F, 4F, 3F),
                PartPose.offsetAndRotation(-20.3181F, -25.7856F, 6.8F, 0.1416F, -0.0726F, -0.5512F));
        loin.addOrReplaceChild("fl9", CubeListBuilder.create()
                .texOffs(0, 283).addBox(-4F, -1F, -5.5F, 8F, 3F, 11F)
                .texOffs(368, 356).addBox(-2F, 2F, -3.5F, 4F, 1F, 7F)
                .texOffs(96, 372).addBox(-1F, -5F, -1F, 3F, 4F, 3F),
                PartPose.offsetAndRotation(11.4637F, -27.7354F, 11.4F, 0.3708F, -0.0229F, 0.3058F));
        pelvis.addOrReplaceChild("fl10", CubeListBuilder.create()
                .texOffs(80, 310).addBox(-5F, -1F, -5F, 10F, 3F, 10F)
                .texOffs(106, 365).addBox(-3F, 2F, -3F, 6F, 1F, 6F)
                .texOffs(108, 372).addBox(-1F, -5F, -1F, 3F, 4F, 3F),
                PartPose.offsetAndRotation(-8.7151F, -22.5612F, 0F, 0.0271F, 0.4563F, -0.3052F));
        pelvis.addOrReplaceChild("fl11", CubeListBuilder.create()
                .texOffs(0, 297).addBox(-7F, -1F, -5F, 14F, 3F, 10F)
                .texOffs(472, 364).addBox(-5F, 2F, -3F, 10F, 1F, 6F)
                .texOffs(120, 372).addBox(-1F, -5F, -1F, 3F, 4F, 3F),
                PartPose.offsetAndRotation(37.9479F, -15.1287F, 4.6F, 0.017F, 0.2592F, 1.1887F));
        pelvis.addOrReplaceChild("fl12", CubeListBuilder.create()
                .texOffs(394, 335).addBox(-6.5F, -1F, -4F, 13F, 3F, 8F)
                .texOffs(166, 379).addBox(-4.5F, 2F, -2F, 9F, 1F, 4F)
                .texOffs(132, 372).addBox(-1F, -5F, -1F, 3F, 4F, 3F),
                PartPose.offsetAndRotation(-27.1679F, -11.1987F, 9.2F, 0.0461F, 0.0307F, -1.2614F));
        pelvis.addOrReplaceChild("fl13", CubeListBuilder.create()
                .texOffs(48, 297).addBox(-6.5F, -1F, -5F, 13F, 3F, 10F)
                .texOffs(0, 365).addBox(-4.5F, 2F, -3F, 9F, 1F, 6F)
                .texOffs(144, 372).addBox(-1F, -5F, -1F, 3F, 4F, 3F),
                PartPose.offsetAndRotation(25.6431F, -18.1757F, 13.8F, 0.1099F, -0.3551F, 0.9002F));
        PartDefinition hx0 = head.addOrReplaceChild("hx0", CubeListBuilder.create()
                .texOffs(440, 266).addBox(-3F, -3F, 0F, 7F, 7F, 9F)
                .texOffs(146, 365).addBox(-2F, -2F, 9F, 5F, 5F, 2F),
                PartPose.offsetAndRotation(6F, -8F, 2F, 0.5F, 0.55F, 0F));
        PartDefinition hx1 = head.addOrReplaceChild("hx1", CubeListBuilder.create()
                .texOffs(138, 174).addBox(-3F, -3F, 0F, 7F, 7F, 15F),
                PartPose.offsetAndRotation(-6F, -8F, 2F, 0.75F, -0.35F, 0F));
        PartDefinition hx2 = head.addOrReplaceChild("hx2", CubeListBuilder.create()
                .texOffs(256, 195).addBox(-2F, -2F, 0F, 4F, 4F, 16F),
                PartPose.offsetAndRotation(-7F, -2F, 3F, 0F, -0.95F, 0F));
        head.addOrReplaceChild("hc0", CubeListBuilder.create()
                .texOffs(252, 357).addBox(-1.5F, -5F, -1.5F, 3F, 5F, 3F)
                .texOffs(260, 372).addBox(-1F, -10F, -1F, 2F, 5F, 2F)
                .texOffs(100, 379).addBox(-0.5F, -15F, -0.5F, 1F, 5F, 1F),
                PartPose.offsetAndRotation(-6.5F, -8F, -3.5337F, -0.2059F, 0F, -0.75F));
        head.addOrReplaceChild("hc1", CubeListBuilder.create()
                .texOffs(388, 346).addBox(-1.5F, -7F, -1.5F, 3F, 7F, 3F)
                .texOffs(140, 356).addBox(-1F, -14F, -1F, 2F, 7F, 2F)
                .texOffs(508, 346).addBox(-0.5F, -21F, -0.5F, 1F, 7F, 1F),
                PartPose.offsetAndRotation(-3.9F, -8F, 1.03F, -0.3658F, 0F, -0.45F));
        head.addOrReplaceChild("hc2", CubeListBuilder.create()
                .texOffs(400, 346).addBox(-1.5F, -7F, -1.5F, 3F, 7F, 3F)
                .texOffs(148, 356).addBox(-1F, -14F, -1F, 2F, 7F, 2F)
                .texOffs(508, 354).addBox(-0.5F, -21F, -0.5F, 1F, 7F, 1F),
                PartPose.offsetAndRotation(-1.3F, -8F, -2.7178F, -0.1588F, 0F, -0.15F));
        head.addOrReplaceChild("hc3", CubeListBuilder.create()
                .texOffs(412, 346).addBox(-1.5F, -7F, -1.5F, 3F, 7F, 3F)
                .texOffs(156, 356).addBox(-1F, -14F, -1F, 2F, 7F, 2F)
                .texOffs(508, 362).addBox(-0.5F, -21F, -0.5F, 1F, 7F, 1F),
                PartPose.offsetAndRotation(1.3F, -8F, -1.2067F, -0.3954F, 0F, 0.15F));
        head.addOrReplaceChild("hc4", CubeListBuilder.create()
                .texOffs(356, 372).addBox(-1.5F, -3F, -1.5F, 3F, 3F, 3F)
                .texOffs(200, 379).addBox(-1F, -6F, -1F, 2F, 3F, 2F)
                .texOffs(300, 379).addBox(-0.5F, -9F, -0.5F, 1F, 3F, 1F),
                PartPose.offsetAndRotation(3.9F, -8F, 0.2431F, -0.3125F, 0F, 0.45F));
        head.addOrReplaceChild("hc5", CubeListBuilder.create()
                .texOffs(168, 372).addBox(-1.5F, -4F, -1.5F, 3F, 4F, 3F)
                .texOffs(480, 378).addBox(-1F, -8F, -1F, 2F, 4F, 2F)
                .texOffs(284, 379).addBox(-0.5F, -12F, -0.5F, 1F, 4F, 1F),
                PartPose.offsetAndRotation(6.5F, -8F, 1.9724F, -0.2617F, 0F, 0.75F));
        head.addOrReplaceChild("ey0", CubeListBuilder.create()
                .texOffs(368, 372).addBox(-1F, -1F, -2F, 2F, 2F, 4F),
                PartPose.offsetAndRotation(-8F, -7F, -6F, 0F, 0F, 0.2864F));
        head.addOrReplaceChild("ey1", CubeListBuilder.create()
                .texOffs(380, 372).addBox(-1F, -1F, -2F, 2F, 2F, 4F),
                PartPose.offsetAndRotation(-8F, -2F, -4F, 0F, 0F, -0.2466F));
        head.addOrReplaceChild("ey2", CubeListBuilder.create()
                .texOffs(392, 372).addBox(-1F, -1F, -2F, 2F, 2F, 4F),
                PartPose.offsetAndRotation(-8F, -5F, -1F, 0F, 0F, -0.3767F));
        head.addOrReplaceChild("ey3", CubeListBuilder.create()
                .texOffs(404, 372).addBox(-1F, -1F, -2F, 2F, 2F, 4F),
                PartPose.offsetAndRotation(7F, -1F, -5F, 0F, 0F, -0.1961F));
        neck.addOrReplaceChild("nx0", CubeListBuilder.create()
                .texOffs(222, 348).addBox(-2F, -5F, -2F, 4F, 5F, 4F)
                .texOffs(264, 357).addBox(-1.5F, -10F, -1.5F, 3F, 5F, 3F)
                .texOffs(104, 379).addBox(-0.5F, -15F, -0.5F, 1F, 5F, 1F),
                PartPose.offsetAndRotation(3F, -4F, -4F, -0.5F, 0F, 0.55F));
        neck.addOrReplaceChild("nx1", CubeListBuilder.create()
                .texOffs(416, 372).addBox(-1.5F, -3F, -1.5F, 3F, 3F, 3F)
                .texOffs(208, 379).addBox(-1F, -6F, -1F, 2F, 3F, 2F)
                .texOffs(304, 379).addBox(-0.5F, -9F, -0.5F, 1F, 3F, 1F),
                PartPose.offsetAndRotation(-4F, -2F, -7F, -0.2F, 0F, -1F));
        tail.addOrReplaceChild("tx0", CubeListBuilder.create()
                .texOffs(188, 357).addBox(-2F, -4F, -2F, 4F, 4F, 4F)
                .texOffs(180, 372).addBox(-1.5F, -8F, -1.5F, 3F, 4F, 3F)
                .texOffs(288, 379).addBox(-0.5F, -12F, -0.5F, 1F, 4F, 1F),
                PartPose.offsetAndRotation(-3F, -4F, 3F, 0.6F, 0F, -0.5F));
        tail.addOrReplaceChild("tx1", CubeListBuilder.create()
                .texOffs(428, 372).addBox(-1.5F, -3F, -1.5F, 3F, 3F, 3F)
                .texOffs(216, 379).addBox(-1F, -6F, -1F, 2F, 3F, 2F)
                .texOffs(308, 379).addBox(-0.5F, -9F, -0.5F, 1F, 3F, 1F),
                PartPose.offsetAndRotation(4F, -1F, 6F, 0.3F, 0F, 1.1F));
        tail_tip.addOrReplaceChild("tt0", CubeListBuilder.create()
                .texOffs(292, 148).addBox(-1F, -1F, -18F, 4F, 4F, 20F)
                .texOffs(36, 233).addBox(0F, 0F, -30F, 2F, 2F, 16F),
                PartPose.offsetAndRotation(0F, -2F, -4F, 0.75F, 0F, 0F));
        tail_tip.addOrReplaceChild("tt1", CubeListBuilder.create()
                .texOffs(152, 150).addBox(-1F, -1F, -18F, 4F, 4F, 20F)
                .texOffs(72, 233).addBox(0F, 0F, -33F, 2F, 2F, 16F),
                PartPose.offsetAndRotation(1.5637F, -1.247F, -4F, 0.4676F, -0.5864F, 0F));
        tail_tip.addOrReplaceChild("tt2", CubeListBuilder.create()
                .texOffs(90, 151).addBox(-1F, -1F, -18F, 4F, 4F, 20F)
                .texOffs(108, 233).addBox(0F, 0F, -33F, 2F, 2F, 16F),
                PartPose.offsetAndRotation(1.9499F, 0.445F, -4F, -0.1669F, -0.7312F, 0F));
        tail_tip.addOrReplaceChild("tt3", CubeListBuilder.create()
                .texOffs(340, 156).addBox(-1F, -1F, -18F, 4F, 4F, 20F)
                .texOffs(144, 233).addBox(0F, 0F, -31F, 2F, 2F, 16F),
                PartPose.offsetAndRotation(0.8678F, 1.8019F, -4F, -0.6757F, -0.3254F, 0F));
        tail_tip.addOrReplaceChild("tt4", CubeListBuilder.create()
                .texOffs(464, 169).addBox(-1F, -1F, -18F, 4F, 4F, 20F)
                .texOffs(180, 233).addBox(0F, 0F, -29F, 2F, 2F, 16F),
                PartPose.offsetAndRotation(-0.8678F, 1.8019F, -4F, -0.6757F, 0.3254F, 0F));
        tail_tip.addOrReplaceChild("tt5", CubeListBuilder.create()
                .texOffs(0, 171).addBox(-1F, -1F, -18F, 4F, 4F, 20F)
                .texOffs(216, 233).addBox(0F, 0F, -26F, 2F, 2F, 16F),
                PartPose.offsetAndRotation(-1.9499F, 0.445F, -4F, -0.1669F, 0.7312F, 0F));
        tail_tip.addOrReplaceChild("tt6", CubeListBuilder.create()
                .texOffs(388, 171).addBox(-1F, -1F, -18F, 4F, 4F, 20F)
                .texOffs(320, 233).addBox(0F, 0F, -29F, 2F, 2F, 16F),
                PartPose.offsetAndRotation(-1.5637F, -1.247F, -4F, 0.4676F, 0.5864F, 0F));
        left_wing.addOrReplaceChild("left_wx0", CubeListBuilder.create()
                .texOffs(276, 364).addBox(-1.5F, -5F, -1.5F, 3F, 5F, 3F)
                .texOffs(268, 372).addBox(-1F, -10F, -1F, 2F, 5F, 2F)
                .texOffs(108, 379).addBox(-0.5F, -15F, -0.5F, 1F, 5F, 1F),
                PartPose.offsetAndRotation(8F, -3F, -1.9826F, -0.5765F, 0F, 0.2828F));
        left_wing.addOrReplaceChild("left_wx1", CubeListBuilder.create()
                .texOffs(288, 364).addBox(-1.5F, -5F, -1.5F, 3F, 5F, 3F)
                .texOffs(276, 372).addBox(-1F, -10F, -1F, 2F, 5F, 2F)
                .texOffs(112, 379).addBox(-0.5F, -15F, -0.5F, 1F, 5F, 1F),
                PartPose.offsetAndRotation(19F, -3F, -1.4023F, -0.2651F, 0F, -0.3094F));
        left_wing.addOrReplaceChild("left_wx2", CubeListBuilder.create()
                .texOffs(496, 355).addBox(-1.5F, -6F, -1.5F, 3F, 6F, 3F)
                .texOffs(464, 364).addBox(-1F, -12F, -1F, 2F, 6F, 2F)
                .texOffs(332, 372).addBox(-0.5F, -18F, -0.5F, 1F, 6F, 1F),
                PartPose.offsetAndRotation(30F, -3F, 1.0563F, -0.782F, 0F, 0.0206F));
        left_wing.addOrReplaceChild("left_wx3", CubeListBuilder.create()
                .texOffs(130, 365).addBox(-2F, -3F, -2F, 4F, 3F, 4F)
                .texOffs(440, 372).addBox(-1.5F, -6F, -1.5F, 3F, 3F, 3F)
                .texOffs(312, 379).addBox(-0.5F, -9F, -0.5F, 1F, 3F, 1F),
                PartPose.offsetAndRotation(41F, -3F, 2.2475F, -0.2037F, 0F, 0.3615F));
        left_wing.addOrReplaceChild("left_wx4", CubeListBuilder.create()
                .texOffs(410, 356).addBox(-2.5F, -3F, -2.5F, 5F, 3F, 5F)
                .texOffs(452, 372).addBox(-1.5F, -6F, -1.5F, 3F, 3F, 3F)
                .texOffs(224, 379).addBox(-1F, -9F, -1F, 2F, 3F, 2F),
                PartPose.offsetAndRotation(52F, -3F, -2.923F, 0.2357F, 0F, -0.1341F));
        right_wing.addOrReplaceChild("right_wx0", CubeListBuilder.create()
                .texOffs(324, 364).addBox(-1.5F, -5F, -1.5F, 3F, 5F, 3F)
                .texOffs(300, 372).addBox(-1F, -10F, -1F, 2F, 5F, 2F)
                .texOffs(124, 379).addBox(-0.5F, -15F, -0.5F, 1F, 5F, 1F),
                PartPose.offsetAndRotation(-8F, -3F, -2.3044F, -0.7336F, 0F, 0.2721F));
        right_wing.addOrReplaceChild("right_wx1", CubeListBuilder.create()
                .texOffs(276, 325).addBox(-2.5F, -7F, -2.5F, 5F, 7F, 5F)
                .texOffs(424, 346).addBox(-1.5F, -14F, -1.5F, 3F, 7F, 3F)
                .texOffs(180, 356).addBox(-1F, -21F, -1F, 2F, 7F, 2F),
                PartPose.offsetAndRotation(-19F, -3F, 2.3942F, 0.2061F, 0F, -0.2352F));
        right_wing.addOrReplaceChild("right_wx2", CubeListBuilder.create()
                .texOffs(340, 346).addBox(-2F, -6F, -2F, 4F, 6F, 4F)
                .texOffs(0, 356).addBox(-1.5F, -12F, -1.5F, 3F, 6F, 3F)
                .texOffs(336, 372).addBox(-0.5F, -18F, -0.5F, 1F, 6F, 1F),
                PartPose.offsetAndRotation(-30F, -3F, -0.8752F, -0.1441F, 0F, 0.367F));
        right_wing.addOrReplaceChild("right_wx3", CubeListBuilder.create()
                .texOffs(356, 346).addBox(-2F, -6F, -2F, 4F, 6F, 4F)
                .texOffs(12, 356).addBox(-1.5F, -12F, -1.5F, 3F, 6F, 3F)
                .texOffs(340, 372).addBox(-0.5F, -18F, -0.5F, 1F, 6F, 1F),
                PartPose.offsetAndRotation(-41F, -3F, 0.4212F, -0.5652F, 0F, 0.3797F));
        right_wing.addOrReplaceChild("right_wx4", CubeListBuilder.create()
                .texOffs(204, 372).addBox(-1.5F, -4F, -1.5F, 3F, 4F, 3F)
                .texOffs(496, 378).addBox(-1F, -8F, -1F, 2F, 4F, 2F)
                .texOffs(296, 379).addBox(-0.5F, -12F, -0.5F, 1F, 4F, 1F),
                PartPose.offsetAndRotation(-52F, -3F, 0.3268F, 0.2946F, 0F, 0.2265F));
        PartDefinition ring0 = halo.addOrReplaceChild("ring0", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0F, 0F, 28F, 1.1F, 0.35F, 0F));
        PartDefinition ring1 = halo.addOrReplaceChild("ring1", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0F, 0F, 40F, 0.55F, -0.8F, 0F));
        body.addOrReplaceChild("st0", CubeListBuilder.create()
                .texOffs(444, 310).addBox(-4F, -4F, -3F, 8F, 8F, 5F)
                .texOffs(160, 365).addBox(-2F, -2F, -6F, 4F, 4F, 3F)
                .texOffs(392, 378).addBox(-1F, -1F, 2F, 2F, 2F, 4F),
                PartPose.offsetAndRotation(8.4819F, 33F, -7.7813F, 0F, -0.785F, 0F));
        body.addOrReplaceChild("st1", CubeListBuilder.create()
                .texOffs(470, 310).addBox(-4F, -4F, -3F, 8F, 8F, 5F)
                .texOffs(174, 365).addBox(-2F, -2F, -6F, 4F, 4F, 3F)
                .texOffs(404, 378).addBox(-1F, -1F, 2F, 2F, 2F, 4F),
                PartPose.offsetAndRotation(8.4887F, 33F, 7.7751F, 0F, -2.3558F, 0F));
        body.addOrReplaceChild("st2", CubeListBuilder.create()
                .texOffs(196, 312).addBox(-4F, -4F, -3F, 8F, 8F, 5F)
                .texOffs(188, 365).addBox(-2F, -2F, -6F, 4F, 4F, 3F)
                .texOffs(416, 378).addBox(-1F, -1F, 2F, 2F, 2F, 4F),
                PartPose.offsetAndRotation(-8.4819F, 33F, 7.7813F, 0F, -3.9266F, 0F));
        body.addOrReplaceChild("st3", CubeListBuilder.create()
                .texOffs(222, 312).addBox(-4F, -4F, -3F, 8F, 8F, 5F)
                .texOffs(202, 365).addBox(-2F, -2F, -6F, 4F, 4F, 3F)
                .texOffs(428, 378).addBox(-1F, -1F, 2F, 2F, 2F, 4F),
                PartPose.offsetAndRotation(-8.4887F, 33F, -7.7751F, 0F, -5.4974F, 0F));
        head.addOrReplaceChild("heart", CubeListBuilder.create()
                .texOffs(100, 347).addBox(-3F, -3F, -3F, 6F, 3F, 6F),
                PartPose.offsetAndRotation(0F, -10F, -7F, 0.25F, 0F, 0F));
        body.addOrReplaceChild("left_pec", CubeListBuilder.create()
                .texOffs(296, 482).addBox(-7F, -7F, -7F, 14F, 14F, 18F),
                PartPose.offsetAndRotation(10F, 18F, -15F, 0.1F, 0.22F, -0.32F));
        body.addOrReplaceChild("right_pec", CubeListBuilder.create().mirror()
                .texOffs(296, 482).addBox(-7F, -7F, -7F, 14F, 14F, 18F),
                PartPose.offsetAndRotation(-10F, 18F, -15F, 0.1F, -0.22F, 0.32F));
        loin.addOrReplaceChild("left_flank", CubeListBuilder.create()
                .texOffs(0, 479).addBox(-1F, -7F, -9F, 4F, 16F, 18F),
                PartPose.offsetAndRotation(12F, 0F, 8F, 0F, 0F, -0.1F));
        loin.addOrReplaceChild("right_flank", CubeListBuilder.create().mirror()
                .texOffs(0, 479).addBox(-3F, -7F, -9F, 4F, 16F, 18F),
                PartPose.offsetAndRotation(-12F, 0F, 8F, 0F, 0F, 0.1F));
        body.addOrReplaceChild("plate0", CubeListBuilder.create()
                .texOffs(416, 564).addBox(-15F, -3F, 0F, 30F, 7F, 16F),
                PartPose.offsetAndRotation(0F, -7F, -19F, 0.2F, 0F, 0F));
        body.addOrReplaceChild("blade0", CubeListBuilder.create()
                .texOffs(174, 515).addBox(-2F, -16F, -4F, 4F, 15F, 11F),
                PartPose.offsetAndRotation(0F, -9F, -10F, -0.5F, 0F, 0F));
        body.addOrReplaceChild("plate1", CubeListBuilder.create()
                .texOffs(170, 564).addBox(-17F, -3F, 0F, 34F, 7F, 16F),
                PartPose.offsetAndRotation(0F, -7F, -8F, 0.2F, 0F, 0F));
        body.addOrReplaceChild("blade1", CubeListBuilder.create()
                .texOffs(44, 479).addBox(-2F, -22F, -4F, 4F, 21F, 11F),
                PartPose.offsetAndRotation(0F, -9F, 1F, -0.5F, 0F, 0F));
        body.addOrReplaceChild("plate2", CubeListBuilder.create()
                .texOffs(416, 541).addBox(-16F, -3F, 0F, 32F, 7F, 16F),
                PartPose.offsetAndRotation(0F, -5F, 3F, 0.2F, 0F, 0F));
        body.addOrReplaceChild("blade2", CubeListBuilder.create()
                .texOffs(42, 443).addBox(-2F, -26F, -4F, 4F, 25F, 11F),
                PartPose.offsetAndRotation(0F, -7F, 12F, -0.5F, 0F, 0F));
        loin.addOrReplaceChild("plate3", CubeListBuilder.create()
                .texOffs(0, 565).addBox(-14F, -3F, 0F, 28F, 7F, 16F),
                PartPose.offsetAndRotation(0F, -10F, -2F, 0.2F, 0F, 0F));
        loin.addOrReplaceChild("blade3", CubeListBuilder.create()
                .texOffs(144, 483).addBox(-2F, -21F, -4F, 4F, 20F, 11F),
                PartPose.offsetAndRotation(0F, -12F, 7F, -0.5F, 0F, 0F));
        loin.addOrReplaceChild("plate4", CubeListBuilder.create()
                .texOffs(274, 543).addBox(-16F, -3F, 0F, 32F, 7F, 16F),
                PartPose.offsetAndRotation(0F, -12F, 9F, 0.2F, 0F, 0F));
        pelvis.addOrReplaceChild("blade4", CubeListBuilder.create()
                .texOffs(144, 514).addBox(-2F, -17F, -4F, 4F, 16F, 11F),
                PartPose.offsetAndRotation(0F, -14F, 2F, -0.5F, 0F, 0F));
        pelvis.addOrReplaceChild("plate5", CubeListBuilder.create()
                .texOffs(270, 566).addBox(-13F, -3F, 0F, 26F, 7F, 16F),
                PartPose.offsetAndRotation(0F, -11F, 4F, 0.2F, 0F, 0F));
        pelvis.addOrReplaceChild("blade5", CubeListBuilder.create()
                .texOffs(130, 587).addBox(-2F, -12F, -4F, 4F, 11F, 11F),
                PartPose.offsetAndRotation(0F, -13F, 13F, -0.5F, 0F, 0F));
        PartDefinition left_rib0 = body.addOrReplaceChild("left_rib0", CubeListBuilder.create()
                .texOffs(160, 587).addBox(-1F, 0F, -2F, 4F, 16F, 6F),
                PartPose.offsetAndRotation(15.5F, 14F, -11F, -0.08F, 0F, -0.1F));
        PartDefinition right_rib0 = body.addOrReplaceChild("right_rib0", CubeListBuilder.create().mirror()
                .texOffs(160, 587).addBox(-3F, 0F, -2F, 4F, 16F, 6F),
                PartPose.offsetAndRotation(-15.5F, 14F, -11F, -0.08F, 0F, 0.1F));
        PartDefinition left_rib1 = body.addOrReplaceChild("left_rib1", CubeListBuilder.create()
                .texOffs(180, 587).addBox(-1F, 0F, -2F, 4F, 16F, 6F),
                PartPose.offsetAndRotation(15.5F, 14F, -3F, 0F, 0F, -0.1F));
        PartDefinition right_rib1 = body.addOrReplaceChild("right_rib1", CubeListBuilder.create().mirror()
                .texOffs(180, 587).addBox(-3F, 0F, -2F, 4F, 16F, 6F),
                PartPose.offsetAndRotation(-15.5F, 14F, -3F, 0F, 0F, 0.1F));
        PartDefinition left_rib2 = body.addOrReplaceChild("left_rib2", CubeListBuilder.create()
                .texOffs(200, 587).addBox(-1F, 0F, -2F, 4F, 16F, 6F),
                PartPose.offsetAndRotation(15.5F, 14F, 5F, 0.08F, 0F, -0.1F));
        PartDefinition right_rib2 = body.addOrReplaceChild("right_rib2", CubeListBuilder.create().mirror()
                .texOffs(200, 587).addBox(-3F, 0F, -2F, 4F, 16F, 6F),
                PartPose.offsetAndRotation(-15.5F, 14F, 5F, 0.08F, 0F, 0.1F));
        PartDefinition left_rib3 = body.addOrReplaceChild("left_rib3", CubeListBuilder.create()
                .texOffs(220, 587).addBox(-1F, 0F, -2F, 4F, 16F, 6F),
                PartPose.offsetAndRotation(15.5F, 14F, 13F, 0.16F, 0F, -0.1F));
        PartDefinition right_rib3 = body.addOrReplaceChild("right_rib3", CubeListBuilder.create().mirror()
                .texOffs(220, 587).addBox(-3F, 0F, -2F, 4F, 16F, 6F),
                PartPose.offsetAndRotation(-15.5F, 14F, 13F, 0.16F, 0F, 0.1F));
        PartDefinition left_pauldron = left_shoulder.addOrReplaceChild("left_pauldron", CubeListBuilder.create()
                .texOffs(364, 481).addBox(-5F, -3F, -12F, 18F, 8F, 25F)
                .texOffs(204, 515).addBox(0F, -7F, -9F, 12F, 5F, 20F),
                PartPose.offsetAndRotation(4F, -11F, -1F, 0F, 0F, 0.42F));
        PartDefinition right_pauldron = right_shoulder.addOrReplaceChild("right_pauldron", CubeListBuilder.create().mirror()
                .texOffs(364, 481).addBox(-13F, -3F, -12F, 18F, 8F, 25F)
                .texOffs(204, 515).addBox(-12F, -7F, -9F, 12F, 5F, 20F),
                PartPose.offsetAndRotation(-4F, -11F, -1F, 0F, 0F, -0.42F));
        left_shoulder.addOrReplaceChild("left_pauldron2", CubeListBuilder.create()
                .texOffs(204, 540).addBox(-3F, -2F, -9F, 16F, 5F, 19F),
                PartPose.offsetAndRotation(9F, 1F, -1F, 0F, 0F, 0.95F));
        right_shoulder.addOrReplaceChild("right_pauldron2", CubeListBuilder.create().mirror()
                .texOffs(204, 540).addBox(-13F, -2F, -9F, 16F, 5F, 19F),
                PartPose.offsetAndRotation(-9F, 1F, -1F, 0F, 0F, -0.95F));
        PartDefinition left_front_leg_tip = left_front_leg.addOrReplaceChild("left_front_leg_tip", CubeListBuilder.create()
                .texOffs(90, 439).addBox(-6F, -4F, -6F, 12F, 32F, 13F)
                .texOffs(88, 565).addBox(-7F, -5F, -9F, 14F, 16F, 7F)
                .texOffs(150, 609).addBox(-6F, 15F, -8F, 12F, 9F, 5F),
                PartPose.offsetAndRotation(0F, 30F, -1F, 0F, 0F, 0F));
        PartDefinition right_front_leg_tip = right_front_leg.addOrReplaceChild("right_front_leg_tip", CubeListBuilder.create().mirror()
                .texOffs(90, 439).addBox(-6F, -4F, -6F, 12F, 32F, 13F)
                .texOffs(88, 565).addBox(-7F, -5F, -9F, 14F, 16F, 7F)
                .texOffs(150, 609).addBox(-6F, 15F, -8F, 12F, 9F, 5F),
                PartPose.offsetAndRotation(0F, 30F, -1F, 0F, 0F, 0F));
        left_hind_leg.addOrReplaceChild("left_haunch", CubeListBuilder.create()
                .texOffs(240, 607).addBox(-2F, -2F, 0F, 5F, 5F, 11F)
                .texOffs(76, 623).addBox(-1F, -1F, 11F, 3F, 3F, 9F),
                PartPose.offsetAndRotation(11F, -8F, 3F, 0.15F, 0.5F, 0.1F));
        right_hind_leg.addOrReplaceChild("right_haunch", CubeListBuilder.create().mirror()
                .texOffs(240, 607).addBox(-3F, -2F, 0F, 5F, 5F, 11F)
                .texOffs(76, 623).addBox(-2F, -1F, 11F, 3F, 3F, 9F),
                PartPose.offsetAndRotation(-11F, -8F, 3F, 0.15F, -0.5F, -0.1F));
        PartDefinition left_hind_leg_tip = left_hind_leg.addOrReplaceChild("left_hind_leg_tip", CubeListBuilder.create()
                .texOffs(316, 436).addBox(-6F, -5F, -6F, 12F, 34F, 12F)
                .texOffs(0, 540).addBox(-5F, -1F, 4F, 10F, 18F, 7F)
                .texOffs(372, 541).addBox(-7F, -7F, -10F, 14F, 16F, 8F)
                .texOffs(304, 589).addBox(-5F, 10F, -8F, 10F, 12F, 5F),
                PartPose.offsetAndRotation(0F, 31F, -2F, 0F, 0F, 0F));
        PartDefinition right_hind_leg_tip = right_hind_leg.addOrReplaceChild("right_hind_leg_tip", CubeListBuilder.create().mirror()
                .texOffs(316, 436).addBox(-6F, -5F, -6F, 12F, 34F, 12F)
                .texOffs(0, 540).addBox(-5F, -1F, 4F, 10F, 18F, 7F)
                .texOffs(372, 541).addBox(-7F, -7F, -10F, 14F, 16F, 8F)
                .texOffs(304, 589).addBox(-5F, 10F, -8F, 10F, 12F, 5F),
                PartPose.offsetAndRotation(0F, 31F, -2F, 0F, 0F, 0F));
        left_wing.addOrReplaceChild("left_wing_root", CubeListBuilder.create()
                .texOffs(0, 513).addBox(-6F, -6F, -8F, 17F, 12F, 15F)
                .texOffs(48, 588).addBox(-1F, -8F, -8F, 15F, 5F, 15F),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0F, 0F));
        right_wing.addOrReplaceChild("right_wing_root", CubeListBuilder.create().mirror()
                .texOffs(0, 513).addBox(-11F, -6F, -8F, 17F, 12F, 15F)
                .texOffs(48, 588).addBox(-14F, -8F, -8F, 15F, 5F, 15F),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0F, 0F));
        PartDefinition left_horn_mid = left_horn.addOrReplaceChild("left_horn_mid", CubeListBuilder.create()
                .texOffs(450, 231).addBox(-2F, -2F, 0F, 5F, 5F, 13F),
                PartPose.offsetAndRotation(0F, 0F, 12F, 0.38F, 0.1F, 0F));
        PartDefinition right_horn_mid = right_horn.addOrReplaceChild("right_horn_mid", CubeListBuilder.create().mirror()
                .texOffs(450, 231).addBox(-3F, -2F, 0F, 5F, 5F, 13F),
                PartPose.offsetAndRotation(0F, 0F, 12F, 0.38F, -0.1F, 0F));
        left_tusk.addOrReplaceChild("left_tusk_tip", CubeListBuilder.create()
                .texOffs(420, 323).addBox(-1F, -1F, 0F, 2F, 2F, 10F),
                PartPose.offsetAndRotation(0F, 0F, 8F, 0.55F, -0.2F, 0F));
        right_tusk.addOrReplaceChild("right_tusk_tip", CubeListBuilder.create().mirror()
                .texOffs(420, 323).addBox(-1F, -1F, 0F, 2F, 2F, 10F),
                PartPose.offsetAndRotation(0F, 0F, 8F, 0.55F, 0.2F, 0F));
        core.addOrReplaceChild("core_shell", CubeListBuilder.create()
                .texOffs(272, 254).addBox(-4F, -4F, -4F, 8F, 8F, 8F, new CubeDeformation(0.4F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0.785F, 0F, 0.785F));
        left_wing_tip.addOrReplaceChild("left_wing_ray", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-1F, -1F, 2F, 2F, 2F, 62F),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0.62F, 0F));
        right_wing_tip.addOrReplaceChild("right_wing_ray", CubeListBuilder.create().mirror()
                .texOffs(0, 0).addBox(-1F, -1F, 2F, 2F, 2F, 62F),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, -0.62F, 0F));
        left_wing_tip.addOrReplaceChild("left_wing_claw", CubeListBuilder.create()
                .texOffs(120, 196).addBox(-1F, -1F, 0F, 3F, 3F, 16F),
                PartPose.offsetAndRotation(56F, 0F, 0F, 0F, 1.9F, 0F));
        right_wing_tip.addOrReplaceChild("right_wing_claw", CubeListBuilder.create().mirror()
                .texOffs(120, 196).addBox(-2F, -1F, 0F, 3F, 3F, 16F),
                PartPose.offsetAndRotation(-56F, 0F, 0F, 0F, -1.9F, 0F));
        hx0.addOrReplaceChild("hx0c", CubeListBuilder.create()
                .texOffs(446, 356).addBox(-2F, -4F, -2F, 4F, 4F, 4F)
                .texOffs(156, 372).addBox(-1.5F, -8F, -1.5F, 3F, 4F, 3F)
                .texOffs(280, 379).addBox(-0.5F, -12F, -0.5F, 1F, 4F, 1F),
                PartPose.offsetAndRotation(1F, 0F, 10F, -1.35F, 0F, 0F));
        PartDefinition hx1b = hx1.addOrReplaceChild("hx1b", CubeListBuilder.create()
                .texOffs(80, 195).addBox(-2F, -2F, 0F, 5F, 5F, 15F),
                PartPose.offsetAndRotation(0F, 0F, 14F, -0.45F, 0.3F, 0F));
        hx2.addOrReplaceChild("hx2b", CubeListBuilder.create()
                .texOffs(376, 250).addBox(-1F, -1F, 0F, 3F, 3F, 14F),
                PartPose.offsetAndRotation(0F, 0F, 15F, 0.35F, 0.75F, 0F));
        jaw.addOrReplaceChild("jx0", CubeListBuilder.create()
                .texOffs(164, 356).addBox(-1F, 0F, -1F, 2F, 7F, 2F),
                PartPose.offsetAndRotation(-6F, 3F, -4F, 0.1795F, 0F, -0.8689F));
        jaw.addOrReplaceChild("jx1", CubeListBuilder.create()
                .texOffs(150, 335).addBox(-1F, 0F, -1F, 2F, 10F, 2F),
                PartPose.offsetAndRotation(6F, 3F, -7F, 0.2636F, 0F, 0.5941F));
        jaw.addOrReplaceChild("jx2", CubeListBuilder.create()
                .texOffs(292, 312).addBox(-1F, 0F, -1F, 2F, 11F, 2F),
                PartPose.offsetAndRotation(-6F, 3F, -10F, -0.0914F, 0F, -0.3903F));
        jaw.addOrReplaceChild("jx3", CubeListBuilder.create()
                .texOffs(504, 335).addBox(-1F, 0F, -1F, 2F, 9F, 2F),
                PartPose.offsetAndRotation(6F, 3F, -13F, 0.2245F, 0F, 0.7978F));
        jaw.addOrReplaceChild("jx4", CubeListBuilder.create()
                .texOffs(172, 356).addBox(-1F, 0F, -1F, 2F, 7F, 2F),
                PartPose.offsetAndRotation(-6F, 3F, -16F, -0.2285F, 0F, -0.4699F));
        left_wing_tip.addOrReplaceChild("left_wy0", CubeListBuilder.create()
                .texOffs(192, 372).addBox(-1.5F, -4F, -1.5F, 3F, 4F, 3F)
                .texOffs(488, 378).addBox(-1F, -8F, -1F, 2F, 4F, 2F)
                .texOffs(292, 379).addBox(-0.5F, -12F, -0.5F, 1F, 4F, 1F),
                PartPose.offsetAndRotation(3F, -2F, 1.5244F, -0.8974F, 0F, 0.0204F));
        left_wing_tip.addOrReplaceChild("left_wy1", CubeListBuilder.create()
                .texOffs(344, 378).addBox(-1.5F, -3F, -1.5F, 3F, 3F, 3F)
                .texOffs(232, 379).addBox(-1F, -6F, -1F, 2F, 3F, 2F)
                .texOffs(316, 379).addBox(-0.5F, -9F, -0.5F, 1F, 3F, 1F),
                PartPose.offsetAndRotation(15F, -2F, -1.8166F, -0.1414F, 0F, 0.4886F));
        left_wing_tip.addOrReplaceChild("left_wy2", CubeListBuilder.create()
                .texOffs(300, 364).addBox(-1.5F, -5F, -1.5F, 3F, 5F, 3F)
                .texOffs(284, 372).addBox(-1F, -10F, -1F, 2F, 5F, 2F)
                .texOffs(116, 379).addBox(-0.5F, -15F, -0.5F, 1F, 5F, 1F),
                PartPose.offsetAndRotation(27F, -2F, 1.8674F, -0.7647F, 0F, -0.2251F));
        left_wing_tip.addOrReplaceChild("left_wy3", CubeListBuilder.create()
                .texOffs(312, 364).addBox(-1.5F, -5F, -1.5F, 3F, 5F, 3F)
                .texOffs(292, 372).addBox(-1F, -10F, -1F, 2F, 5F, 2F)
                .texOffs(120, 379).addBox(-0.5F, -15F, -0.5F, 1F, 5F, 1F),
                PartPose.offsetAndRotation(39F, -2F, -0.0392F, -0.5161F, 0F, 0.3499F));
        right_wing_tip.addOrReplaceChild("right_wy0", CubeListBuilder.create()
                .texOffs(336, 364).addBox(-1.5F, -5F, -1.5F, 3F, 5F, 3F)
                .texOffs(308, 372).addBox(-1F, -10F, -1F, 2F, 5F, 2F)
                .texOffs(128, 379).addBox(-0.5F, -15F, -0.5F, 1F, 5F, 1F),
                PartPose.offsetAndRotation(-3F, -2F, -0.8192F, -0.3902F, 0F, -0.3971F));
        right_wing_tip.addOrReplaceChild("right_wy1", CubeListBuilder.create()
                .texOffs(356, 378).addBox(-1.5F, -3F, -1.5F, 3F, 3F, 3F)
                .texOffs(240, 379).addBox(-1F, -6F, -1F, 2F, 3F, 2F)
                .texOffs(320, 379).addBox(-0.5F, -9F, -0.5F, 1F, 3F, 1F),
                PartPose.offsetAndRotation(-15F, -2F, 1.8399F, -0.1063F, 0F, -0.2905F));
        right_wing_tip.addOrReplaceChild("right_wy2", CubeListBuilder.create()
                .texOffs(348, 364).addBox(-1.5F, -5F, -1.5F, 3F, 5F, 3F)
                .texOffs(316, 372).addBox(-1F, -10F, -1F, 2F, 5F, 2F)
                .texOffs(132, 379).addBox(-0.5F, -15F, -0.5F, 1F, 5F, 1F),
                PartPose.offsetAndRotation(-27F, -2F, -0.7293F, -0.1827F, 0F, -0.2891F));
        right_wing_tip.addOrReplaceChild("right_wy3", CubeListBuilder.create()
                .texOffs(360, 364).addBox(-1.5F, -5F, -1.5F, 3F, 5F, 3F)
                .texOffs(324, 372).addBox(-1F, -10F, -1F, 2F, 5F, 2F)
                .texOffs(136, 379).addBox(-0.5F, -15F, -0.5F, 1F, 5F, 1F),
                PartPose.offsetAndRotation(-39F, -2F, 1.1546F, 0.0908F, 0F, 0.1749F));
        ring0.addOrReplaceChild("rg0_0", CubeListBuilder.create()
                .texOffs(422, 267).addBox(-2F, -11F, -2F, 4F, 11F, 4F)
                .texOffs(372, 364).addBox(-1F, 0F, -1F, 3F, 5F, 3F),
                PartPose.offsetAndRotation(-5.6362F, -55.5901F, -3.2076F, -0.5704F, -0.163F, 0.2314F));
        ring0.addOrReplaceChild("rg0_1", CubeListBuilder.create()
                .texOffs(162, 323).addBox(-5F, -4F, -3F, 10F, 7F, 5F),
                PartPose.offsetAndRotation(22.1638F, -40.4328F, 1.8144F, -0.0411F, -0.2402F, 0.5504F));
        ring0.addOrReplaceChild("rg0_3", CubeListBuilder.create()
                .texOffs(304, 254).addBox(-2F, -12F, -2F, 4F, 12F, 4F)
                .texOffs(24, 356).addBox(-1F, 0F, -1F, 3F, 6F, 3F),
                PartPose.offsetAndRotation(52.6567F, -5.8215F, -1.6778F, -0.636F, -0.3414F, 1.2087F));
        ring0.addOrReplaceChild("rg0_4", CubeListBuilder.create()
                .texOffs(416, 232).addBox(-5F, -6F, -3F, 10F, 12F, 6F),
                PartPose.offsetAndRotation(55.8918F, 14.4007F, -0.7242F, -0.3684F, 0.5792F, 1.999F));
        ring0.addOrReplaceChild("rg0_5", CubeListBuilder.create()
                .texOffs(360, 323).addBox(-5F, -3F, -3F, 9F, 6F, 6F),
                PartPose.offsetAndRotation(33.3679F, 33.2427F, -4.19F, 0.3282F, 0.258F, 2.543F));
        ring0.addOrReplaceChild("rg0_7", CubeListBuilder.create()
                .texOffs(198, 282).addBox(-3F, -5F, -3F, 6F, 10F, 5F),
                PartPose.offsetAndRotation(-16.3915F, 46.3736F, -2.8661F, -0.3652F, -0.0068F, 3.5073F));
        ring0.addOrReplaceChild("rg0_8", CubeListBuilder.create()
                .texOffs(208, 337).addBox(-3F, -3F, -3F, 5F, 6F, 5F),
                PartPose.offsetAndRotation(-30.2131F, 42.3121F, 0.3284F, 0.2203F, -0.0127F, 4.1755F));
        ring0.addOrReplaceChild("rg0_9", CubeListBuilder.create()
                .texOffs(496, 310).addBox(-2F, -9F, -2F, 4F, 9F, 4F)
                .texOffs(216, 372).addBox(-1F, 0F, -1F, 3F, 4F, 3F),
                PartPose.offsetAndRotation(-45.5771F, 13.7209F, 2.8763F, -0.6025F, 0.2222F, 4.8533F));
        ring0.addOrReplaceChild("rg0_10", CubeListBuilder.create()
                .texOffs(296, 200).addBox(-6F, -7F, -3F, 11F, 14F, 5F),
                PartPose.offsetAndRotation(-53.028F, -5.9365F, 0.9014F, -0.1687F, -0.1213F, 4.6151F));
        ring0.addOrReplaceChild("rg0_11", CubeListBuilder.create()
                .texOffs(320, 251).addBox(-6F, -5F, -3F, 11F, 10F, 6F),
                PartPose.offsetAndRotation(-36.748F, -32.4368F, 1.672F, -0.6131F, 0.683F, 5.7945F));
        ring0.addOrReplaceChild("rg0_12", CubeListBuilder.create()
                .texOffs(244, 337).addBox(-2F, -7F, -2F, 4F, 7F, 4F)
                .texOffs(368, 378).addBox(-1F, 0F, -1F, 3F, 3F, 3F),
                PartPose.offsetAndRotation(-21.1407F, -53.2781F, -0.9144F, -0.4291F, 0.2485F, 5.7223F));
        ring1.addOrReplaceChild("rg1_0", CubeListBuilder.create()
                .texOffs(372, 346).addBox(-2F, -6F, -2F, 4F, 6F, 4F)
                .texOffs(380, 378).addBox(-1F, 0F, -1F, 3F, 3F, 3F),
                PartPose.offsetAndRotation(-4.6865F, -61.7105F, 4.5178F, -0.572F, -0.2024F, -0.108F));
        ring1.addOrReplaceChild("rg1_1", CubeListBuilder.create()
                .texOffs(244, 285).addBox(-4F, -5F, -2F, 7F, 10F, 4F),
                PartPose.offsetAndRotation(27.1644F, -57.8443F, -1.8758F, 0.1058F, 0.0726F, 0.5502F));
        ring1.addOrReplaceChild("rg1_2", CubeListBuilder.create()
                .texOffs(390, 323).addBox(-5F, -4F, -3F, 10F, 7F, 5F),
                PartPose.offsetAndRotation(43.1275F, -55.0942F, 0.1737F, -0.0947F, -0.6032F, 0.8262F));
        ring1.addOrReplaceChild("rg1_4", CubeListBuilder.create()
                .texOffs(168, 282).addBox(-5F, -5F, -3F, 10F, 10F, 5F),
                PartPose.offsetAndRotation(64.1386F, -6.3964F, -1.2626F, -0.2959F, -0.5705F, 1.0875F));
        ring1.addOrReplaceChild("rg1_5", CubeListBuilder.create()
                .texOffs(66, 335).addBox(-4F, -5F, -2F, 7F, 9F, 3F),
                PartPose.offsetAndRotation(66.5478F, 17.5998F, 2.6963F, -0.655F, 0.4002F, 1.5533F));
        ring1.addOrReplaceChild("rg1_6", CubeListBuilder.create()
                .texOffs(376, 282).addBox(-2F, -11F, -2F, 4F, 11F, 4F)
                .texOffs(384, 364).addBox(-1F, 0F, -1F, 3F, 5F, 3F),
                PartPose.offsetAndRotation(45.8447F, 42.7793F, -0.0543F, -0.3016F, -0.3134F, 2.3208F));
        ring1.addOrReplaceChild("rg1_8", CubeListBuilder.create()
                .texOffs(482, 249).addBox(-5F, -6F, -3F, 9F, 12F, 5F),
                PartPose.offsetAndRotation(6.7193F, 62.2789F, 3.9167F, 0.2908F, 0.138F, 3.0925F));
        ring1.addOrReplaceChild("rg1_10", CubeListBuilder.create()
                .texOffs(220, 285).addBox(-5F, -6F, -2F, 9F, 11F, 3F),
                PartPose.offsetAndRotation(-32.264F, 52.9938F, 4.9393F, 0.1995F, -0.4999F, 4.0061F));
        ring1.addOrReplaceChild("rg1_12", CubeListBuilder.create()
                .texOffs(252, 233).addBox(-2F, -14F, -2F, 4F, 14F, 4F)
                .texOffs(436, 346).addBox(-1F, 0F, -1F, 3F, 7F, 3F),
                PartPose.offsetAndRotation(-63.008F, 24.8238F, -3.7283F, 0.2582F, -0.0398F, 3.9564F));
        ring1.addOrReplaceChild("rg1_13", CubeListBuilder.create()
                .texOffs(234, 196).addBox(-3F, -7F, -3F, 5F, 14F, 5F),
                PartPose.offsetAndRotation(-64.8344F, -2.1707F, -2.0603F, 0.4563F, 0.1739F, 5.0262F));
        ring1.addOrReplaceChild("rg1_14", CubeListBuilder.create()
                .texOffs(330, 282).addBox(-4F, -5F, -3F, 8F, 10F, 5F),
                PartPose.offsetAndRotation(-62.0301F, -33.8379F, -3.6029F, 0.6258F, -0.5829F, 4.9553F));
        ring1.addOrReplaceChild("rg1_15", CubeListBuilder.create()
                .texOffs(392, 282).addBox(-2F, -11F, -2F, 4F, 11F, 4F)
                .texOffs(396, 364).addBox(-1F, 0F, -1F, 3F, 5F, 3F),
                PartPose.offsetAndRotation(-44.3315F, -52.2331F, 2.8877F, 0.0742F, -0.6038F, 5.1559F));
        ring1.addOrReplaceChild("rg1_16", CubeListBuilder.create()
                .texOffs(354, 251).addBox(-4F, -6F, -2F, 7F, 12F, 4F),
                PartPose.offsetAndRotation(-23.3175F, -68.1128F, -2.0661F, 0.196F, -0.1326F, 6.0531F));
        PartDefinition ec0 = ring0.addOrReplaceChild("ec0", CubeListBuilder.create(),
                PartPose.offsetAndRotation(20.0954F, -64.9629F, 0F, 0F, 0F, 0.3F));
        PartDefinition ec1 = ring0.addOrReplaceChild("ec1", CubeListBuilder.create(),
                PartPose.offsetAndRotation(66.3072F, -15.0783F, 0F, 0F, 0F, 1.3472F));
        PartDefinition ec2 = ring0.addOrReplaceChild("ec2", CubeListBuilder.create(),
                PartPose.offsetAndRotation(46.2118F, 49.8845F, 0F, 0F, 0F, 2.3944F));
        PartDefinition ec3 = ring0.addOrReplaceChild("ec3", CubeListBuilder.create(),
                PartPose.offsetAndRotation(-20.0954F, 64.9629F, 0F, 0F, 0F, 3.4416F));
        PartDefinition ec4 = ring0.addOrReplaceChild("ec4", CubeListBuilder.create(),
                PartPose.offsetAndRotation(-66.3072F, 15.0783F, 0F, 0F, 0F, 4.4888F));
        PartDefinition ec5 = ring0.addOrReplaceChild("ec5", CubeListBuilder.create(),
                PartPose.offsetAndRotation(-46.2118F, -49.8845F, 0F, 0F, 0F, 5.536F));
        left_rib0.addOrReplaceChild("left_rib0_end", CubeListBuilder.create()
                .texOffs(108, 588).addBox(-2F, -1F, -1F, 3F, 13F, 4F),
                PartPose.offsetAndRotation(1F, 15F, 0F, 0F, 0F, 1.05F));
        right_rib0.addOrReplaceChild("right_rib0_end", CubeListBuilder.create().mirror()
                .texOffs(108, 588).addBox(-1F, -1F, -1F, 3F, 13F, 4F),
                PartPose.offsetAndRotation(-1F, 15F, 0F, 0F, 0F, -1.05F));
        left_rib1.addOrReplaceChild("left_rib1_end", CubeListBuilder.create()
                .texOffs(390, 588).addBox(-2F, -1F, -1F, 3F, 13F, 4F),
                PartPose.offsetAndRotation(1F, 15F, 0F, 0F, 0F, 1.05F));
        right_rib1.addOrReplaceChild("right_rib1_end", CubeListBuilder.create().mirror()
                .texOffs(390, 588).addBox(-1F, -1F, -1F, 3F, 13F, 4F),
                PartPose.offsetAndRotation(-1F, 15F, 0F, 0F, 0F, -1.05F));
        left_rib2.addOrReplaceChild("left_rib2_end", CubeListBuilder.create()
                .texOffs(334, 589).addBox(-2F, -1F, -1F, 3F, 13F, 4F),
                PartPose.offsetAndRotation(1F, 15F, 0F, 0F, 0F, 1.05F));
        right_rib2.addOrReplaceChild("right_rib2_end", CubeListBuilder.create().mirror()
                .texOffs(334, 589).addBox(-1F, -1F, -1F, 3F, 13F, 4F),
                PartPose.offsetAndRotation(-1F, 15F, 0F, 0F, 0F, -1.05F));
        left_rib3.addOrReplaceChild("left_rib3_end", CubeListBuilder.create()
                .texOffs(108, 605).addBox(-2F, -1F, -1F, 3F, 13F, 4F),
                PartPose.offsetAndRotation(1F, 15F, 0F, 0F, 0F, 1.05F));
        right_rib3.addOrReplaceChild("right_rib3_end", CubeListBuilder.create().mirror()
                .texOffs(108, 605).addBox(-1F, -1F, -1F, 3F, 13F, 4F),
                PartPose.offsetAndRotation(-1F, 15F, 0F, 0F, 0F, -1.05F));
        left_pauldron.addOrReplaceChild("left_pauldron_horn", CubeListBuilder.create()
                .texOffs(354, 588).addBox(-3F, -3F, 0F, 6F, 6F, 12F)
                .texOffs(352, 622).addBox(-2F, -2F, 12F, 4F, 4F, 9F),
                PartPose.offsetAndRotation(12F, -5F, 0F, 0.2F, 0.9F, -0.3F));
        right_pauldron.addOrReplaceChild("right_pauldron_horn", CubeListBuilder.create().mirror()
                .texOffs(354, 588).addBox(-3F, -3F, 0F, 6F, 6F, 12F)
                .texOffs(352, 622).addBox(-2F, -2F, 12F, 4F, 4F, 9F),
                PartPose.offsetAndRotation(-12F, -5F, 0F, 0.2F, -0.9F, 0.3F));
        left_front_leg_tip.addOrReplaceChild("left_elbow", CubeListBuilder.create()
                .texOffs(184, 609).addBox(-2.5F, -2.5F, 0F, 5F, 5F, 9F)
                .texOffs(28, 621).addBox(-1.5F, -1.5F, 9F, 3F, 3F, 7F),
                PartPose.offsetAndRotation(0F, -1F, 5F, 0.95F, 0F, 0F));
        right_front_leg_tip.addOrReplaceChild("right_elbow", CubeListBuilder.create().mirror()
                .texOffs(184, 609).addBox(-2.5F, -2.5F, 0F, 5F, 5F, 9F)
                .texOffs(28, 621).addBox(-1.5F, -1.5F, 9F, 3F, 3F, 7F),
                PartPose.offsetAndRotation(0F, -1F, 5F, 0.95F, 0F, 0F));
        PartDefinition left_front_foot = left_front_leg_tip.addOrReplaceChild("left_front_foot", CubeListBuilder.create()
                .texOffs(104, 541).addBox(-8F, 0F, -10F, 16F, 7F, 17F)
                .texOffs(304, 606).addBox(-7F, -3F, -8F, 14F, 5F, 11F)
                .texOffs(466, 621).addBox(-8F, 1F, -16F, 5F, 6F, 8F)
                .texOffs(300, 622).addBox(-2.5F, 1F, -16F, 5F, 6F, 8F)
                .texOffs(326, 622).addBox(3F, 1F, -16F, 5F, 6F, 8F)
                .texOffs(386, 606).addBox(-7F, 2F, -26F, 3F, 5F, 11F)
                .texOffs(272, 607).addBox(-1.5F, 2F, -26F, 3F, 5F, 11F)
                .texOffs(48, 608).addBox(4F, 2F, -26F, 3F, 5F, 11F)
                .texOffs(28, 609).addBox(-1.5F, 1F, 7F, 3F, 5F, 7F),
                PartPose.offsetAndRotation(0F, 28F, 0F, 0F, 0F, 0F));
        PartDefinition right_front_foot = right_front_leg_tip.addOrReplaceChild("right_front_foot", CubeListBuilder.create().mirror()
                .texOffs(104, 541).addBox(-8F, 0F, -10F, 16F, 7F, 17F)
                .texOffs(304, 606).addBox(-7F, -3F, -8F, 14F, 5F, 11F)
                .texOffs(466, 621).addBox(3F, 1F, -16F, 5F, 6F, 8F)
                .texOffs(300, 622).addBox(-2.5F, 1F, -16F, 5F, 6F, 8F)
                .texOffs(326, 622).addBox(-8F, 1F, -16F, 5F, 6F, 8F)
                .texOffs(386, 606).addBox(4F, 2F, -26F, 3F, 5F, 11F)
                .texOffs(272, 607).addBox(-1.5F, 2F, -26F, 3F, 5F, 11F)
                .texOffs(48, 608).addBox(-7F, 2F, -26F, 3F, 5F, 11F)
                .texOffs(28, 609).addBox(-1.5F, 1F, 7F, 3F, 5F, 7F),
                PartPose.offsetAndRotation(0F, 28F, 0F, 0F, 0F, 0F));
        PartDefinition left_hind_hock = left_hind_leg_tip.addOrReplaceChild("left_hind_hock", CubeListBuilder.create()
                .texOffs(0, 443).addBox(-5F, -5F, -5F, 10F, 25F, 11F)
                .texOffs(130, 565).addBox(-6F, -3F, -7F, 12F, 17F, 5F),
                PartPose.offsetAndRotation(0F, 29F, 1F, 0F, 0F, 0F));
        PartDefinition right_hind_hock = right_hind_leg_tip.addOrReplaceChild("right_hind_hock", CubeListBuilder.create().mirror()
                .texOffs(0, 443).addBox(-5F, -5F, -5F, 10F, 25F, 11F)
                .texOffs(130, 565).addBox(-6F, -3F, -7F, 12F, 17F, 5F),
                PartPose.offsetAndRotation(0F, 29F, 1F, 0F, 0F, 0F));
        left_horn_mid.addOrReplaceChild("left_horn_tip", CubeListBuilder.create()
                .texOffs(268, 237).addBox(-1F, -1F, 0F, 3F, 3F, 14F),
                PartPose.offsetAndRotation(0.5F, 0.5F, 12F, 0.42F, -0.25F, 0F));
        right_horn_mid.addOrReplaceChild("right_horn_tip", CubeListBuilder.create().mirror()
                .texOffs(268, 237).addBox(-2F, -1F, 0F, 3F, 3F, 14F),
                PartPose.offsetAndRotation(-0.5F, 0.5F, 12F, 0.42F, 0.25F, 0F));
        hx1b.addOrReplaceChild("hx1c", CubeListBuilder.create()
                .texOffs(196, 196).addBox(-1F, -1F, 0F, 3F, 3F, 16F),
                PartPose.offsetAndRotation(0F, 0F, 14F, -0.55F, 0.35F, 0F));
        ec0.addOrReplaceChild("ecb0", CubeListBuilder.create()
                .texOffs(408, 296).addBox(-2F, -5F, -2F, 4F, 10F, 4F)
                .texOffs(504, 378).addBox(-1F, -9F, -1F, 2F, 4F, 2F)
                .texOffs(0, 379).addBox(-1F, 5F, -1F, 2F, 4F, 2F),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0.785F, 0F));
        ec1.addOrReplaceChild("ecb1", CubeListBuilder.create()
                .texOffs(424, 296).addBox(-2F, -5F, -2F, 4F, 10F, 4F)
                .texOffs(8, 379).addBox(-1F, -9F, -1F, 2F, 4F, 2F)
                .texOffs(16, 379).addBox(-1F, 5F, -1F, 2F, 4F, 2F),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0.785F, 0F));
        ec2.addOrReplaceChild("ecb2", CubeListBuilder.create()
                .texOffs(440, 296).addBox(-2F, -5F, -2F, 4F, 10F, 4F)
                .texOffs(24, 379).addBox(-1F, -9F, -1F, 2F, 4F, 2F)
                .texOffs(32, 379).addBox(-1F, 5F, -1F, 2F, 4F, 2F),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0.785F, 0F));
        ec3.addOrReplaceChild("ecb3", CubeListBuilder.create()
                .texOffs(456, 296).addBox(-2F, -5F, -2F, 4F, 10F, 4F)
                .texOffs(40, 379).addBox(-1F, -9F, -1F, 2F, 4F, 2F)
                .texOffs(48, 379).addBox(-1F, 5F, -1F, 2F, 4F, 2F),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0.785F, 0F));
        ec4.addOrReplaceChild("ecb4", CubeListBuilder.create()
                .texOffs(472, 296).addBox(-2F, -5F, -2F, 4F, 10F, 4F)
                .texOffs(56, 379).addBox(-1F, -9F, -1F, 2F, 4F, 2F)
                .texOffs(64, 379).addBox(-1F, 5F, -1F, 2F, 4F, 2F),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0.785F, 0F));
        ec5.addOrReplaceChild("ecb5", CubeListBuilder.create()
                .texOffs(488, 296).addBox(-2F, -5F, -2F, 4F, 10F, 4F)
                .texOffs(72, 379).addBox(-1F, -9F, -1F, 2F, 4F, 2F)
                .texOffs(80, 379).addBox(-1F, 5F, -1F, 2F, 4F, 2F),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0.785F, 0F));
        left_hind_hock.addOrReplaceChild("left_hock_spur", CubeListBuilder.create()
                .texOffs(212, 609).addBox(-2.5F, -2.5F, 0F, 5F, 5F, 9F)
                .texOffs(100, 623).addBox(-1.5F, -1.5F, 9F, 3F, 3F, 8F),
                PartPose.offsetAndRotation(0F, -3F, 4F, 0.75F, 0F, 0F));
        right_hind_hock.addOrReplaceChild("right_hock_spur", CubeListBuilder.create().mirror()
                .texOffs(212, 609).addBox(-2.5F, -2.5F, 0F, 5F, 5F, 9F)
                .texOffs(100, 623).addBox(-1.5F, -1.5F, 9F, 3F, 3F, 8F),
                PartPose.offsetAndRotation(0F, -3F, 4F, 0.75F, 0F, 0F));
        PartDefinition left_hind_foot = left_hind_hock.addOrReplaceChild("left_hind_foot", CubeListBuilder.create()
                .texOffs(34, 541).addBox(-9F, 0F, -11F, 18F, 7F, 17F)
                .texOffs(414, 608).addBox(-8F, -3F, -9F, 16F, 5F, 10F)
                .texOffs(76, 608).addBox(-9F, 1F, -18F, 5F, 6F, 9F)
                .texOffs(0, 609).addBox(-2.5F, 1F, -18F, 5F, 6F, 9F)
                .texOffs(122, 609).addBox(4F, 1F, -18F, 5F, 6F, 9F)
                .texOffs(480, 587).addBox(-8F, 2F, -30F, 3F, 5F, 13F)
                .texOffs(240, 589).addBox(-1.5F, 2F, -30F, 3F, 5F, 13F)
                .texOffs(272, 589).addBox(5F, 2F, -30F, 3F, 5F, 13F)
                .texOffs(378, 622).addBox(-1.5F, 1F, 5F, 3F, 5F, 8F),
                PartPose.offsetAndRotation(0F, 20F, 0F, 0F, 0F, 0F));
        PartDefinition right_hind_foot = right_hind_hock.addOrReplaceChild("right_hind_foot", CubeListBuilder.create().mirror()
                .texOffs(34, 541).addBox(-9F, 0F, -11F, 18F, 7F, 17F)
                .texOffs(414, 608).addBox(-8F, -3F, -9F, 16F, 5F, 10F)
                .texOffs(76, 608).addBox(4F, 1F, -18F, 5F, 6F, 9F)
                .texOffs(0, 609).addBox(-2.5F, 1F, -18F, 5F, 6F, 9F)
                .texOffs(122, 609).addBox(-9F, 1F, -18F, 5F, 6F, 9F)
                .texOffs(480, 587).addBox(5F, 2F, -30F, 3F, 5F, 13F)
                .texOffs(240, 589).addBox(-1.5F, 2F, -30F, 3F, 5F, 13F)
                .texOffs(272, 589).addBox(-8F, 2F, -30F, 3F, 5F, 13F)
                .texOffs(378, 622).addBox(-1.5F, 1F, 5F, 3F, 5F, 8F),
                PartPose.offsetAndRotation(0F, 20F, 0F, 0F, 0F, 0F));
        if (Boolean.getBoolean("os")) body.addOrReplaceChild("os0", CubeListBuilder.create().texOffs(120, 1010).addBox(-2F, 8F, -26F, 4F, 4F, 44F), PartPose.ZERO);
        if (Boolean.getBoolean("os")) loin.addOrReplaceChild("os1", CubeListBuilder.create().texOffs(120, 1010).addBox(-2F, -2F, 0F, 4F, 4F, 18F), PartPose.ZERO);
        if (Boolean.getBoolean("os")) pelvis.addOrReplaceChild("os2", CubeListBuilder.create().texOffs(120, 1010).addBox(-2F, -2F, 0F, 4F, 4F, 20F), PartPose.ZERO);
        if (Boolean.getBoolean("os")) body.addOrReplaceChild("os3", CubeListBuilder.create().texOffs(240, 1010).addBox(0F, 8F, -11F, 17F, 2F, 2F), PartPose.ZERO);
        if (Boolean.getBoolean("os")) pelvis.addOrReplaceChild("os4", CubeListBuilder.create().texOffs(360, 1010).addBox(0F, 3F, 6F, 17F, 2F, 2F), PartPose.ZERO);
        if (Boolean.getBoolean("os")) left_shoulder.addOrReplaceChild("os5", CubeListBuilder.create().texOffs(240, 1010).addBox(0F, -8F, -1.5F, 3F, 15F, 3F), PartPose.ZERO);
        if (Boolean.getBoolean("os")) left_front_leg.addOrReplaceChild("os6", CubeListBuilder.create().texOffs(240, 1010).addBox(-2F, 0F, -2F, 4F, 30F, 4F), PartPose.ZERO);
        if (Boolean.getBoolean("os")) left_front_leg_tip.addOrReplaceChild("os7", CubeListBuilder.create().texOffs(240, 1010).addBox(-2F, 0F, -2F, 4F, 28F, 4F), PartPose.ZERO);
        if (Boolean.getBoolean("os")) left_front_foot.addOrReplaceChild("os8", CubeListBuilder.create().texOffs(240, 1010).addBox(-1.5F, 0F, -14F, 3F, 3F, 14F), PartPose.ZERO);
        if (Boolean.getBoolean("os")) left_hind_leg.addOrReplaceChild("os9", CubeListBuilder.create().texOffs(360, 1010).addBox(-2F, 0F, -2F, 4F, 31F, 4F), PartPose.ZERO);
        if (Boolean.getBoolean("os")) left_hind_leg_tip.addOrReplaceChild("os10", CubeListBuilder.create().texOffs(360, 1010).addBox(-2F, 0F, -1.5F, 4F, 29F, 4F), PartPose.ZERO);
        if (Boolean.getBoolean("os")) left_hind_hock.addOrReplaceChild("os11", CubeListBuilder.create().texOffs(360, 1010).addBox(-2F, 0F, -2F, 4F, 20F, 4F), PartPose.ZERO);
        if (Boolean.getBoolean("os")) left_hind_foot.addOrReplaceChild("os12", CubeListBuilder.create().texOffs(360, 1010).addBox(-1.5F, 0F, -16F, 3F, 3F, 16F), PartPose.ZERO);
        if (Boolean.getBoolean("os")) left_wing.addOrReplaceChild("os13", CubeListBuilder.create().texOffs(0, 1010).addBox(0F, -1F, -1F, 56F, 2F, 2F), PartPose.ZERO);
        if (Boolean.getBoolean("os")) left_wing_tip.addOrReplaceChild("os14", CubeListBuilder.create().texOffs(0, 1010).addBox(0F, -1F, -1F, 56F, 2F, 2F), PartPose.ZERO);
        if (Boolean.getBoolean("os")) body.addOrReplaceChild("os15", CubeListBuilder.create().texOffs(240, 1010).addBox(-17F, 8F, -11F, 17F, 2F, 2F), PartPose.ZERO);
        if (Boolean.getBoolean("os")) pelvis.addOrReplaceChild("os16", CubeListBuilder.create().texOffs(360, 1010).addBox(-17F, 3F, 6F, 17F, 2F, 2F), PartPose.ZERO);
        if (Boolean.getBoolean("os")) right_shoulder.addOrReplaceChild("os17", CubeListBuilder.create().texOffs(240, 1010).addBox(-3F, -8F, -1.5F, 3F, 15F, 3F), PartPose.ZERO);
        if (Boolean.getBoolean("os")) right_front_leg.addOrReplaceChild("os18", CubeListBuilder.create().texOffs(240, 1010).addBox(-2F, 0F, -2F, 4F, 30F, 4F), PartPose.ZERO);
        if (Boolean.getBoolean("os")) right_front_leg_tip.addOrReplaceChild("os19", CubeListBuilder.create().texOffs(240, 1010).addBox(-2F, 0F, -2F, 4F, 28F, 4F), PartPose.ZERO);
        if (Boolean.getBoolean("os")) right_front_foot.addOrReplaceChild("os20", CubeListBuilder.create().texOffs(240, 1010).addBox(-1.5F, 0F, -14F, 3F, 3F, 14F), PartPose.ZERO);
        if (Boolean.getBoolean("os")) right_hind_leg.addOrReplaceChild("os21", CubeListBuilder.create().texOffs(360, 1010).addBox(-2F, 0F, -2F, 4F, 31F, 4F), PartPose.ZERO);
        if (Boolean.getBoolean("os")) right_hind_leg_tip.addOrReplaceChild("os22", CubeListBuilder.create().texOffs(360, 1010).addBox(-2F, 0F, -1.5F, 4F, 29F, 4F), PartPose.ZERO);
        if (Boolean.getBoolean("os")) right_hind_hock.addOrReplaceChild("os23", CubeListBuilder.create().texOffs(360, 1010).addBox(-2F, 0F, -2F, 4F, 20F, 4F), PartPose.ZERO);
        if (Boolean.getBoolean("os")) right_hind_foot.addOrReplaceChild("os24", CubeListBuilder.create().texOffs(360, 1010).addBox(-1.5F, 0F, -16F, 3F, 3F, 16F), PartPose.ZERO);
        if (Boolean.getBoolean("os")) right_wing.addOrReplaceChild("os25", CubeListBuilder.create().texOffs(0, 1010).addBox(-56F, -1F, -1F, 56F, 2F, 2F), PartPose.ZERO);
        if (Boolean.getBoolean("os")) right_wing_tip.addOrReplaceChild("os26", CubeListBuilder.create().texOffs(0, 1010).addBox(-56F, -1F, -1F, 56F, 2F, 2F), PartPose.ZERO);
        if (Boolean.getBoolean("os")) neck.addOrReplaceChild("os27", CubeListBuilder.create().texOffs(0, 1010).addBox(-1.5F, -1.5F, -10F, 3F, 3F, 10F), PartPose.ZERO);
        if (Boolean.getBoolean("os")) tail.addOrReplaceChild("os28", CubeListBuilder.create().texOffs(0, 1010).addBox(-1.5F, -1.5F, -10F, 3F, 3F, 10F), PartPose.ZERO);
        if (Boolean.getBoolean("os")) tail_tip.addOrReplaceChild("os29", CubeListBuilder.create().texOffs(0, 1010).addBox(-1.5F, -1.5F, -10F, 3F, 3F, 10F), PartPose.ZERO);
        if (Boolean.getBoolean("os")) head.addOrReplaceChild("os30", CubeListBuilder.create().texOffs(0, 1010).addBox(-1.5F, -1F, -20F, 3F, 3F, 20F), PartPose.ZERO);
        if (Boolean.getBoolean("os")) neck.addOrReplaceChild("os31", CubeListBuilder.create().texOffs(0, 1010).addBox(-2.5F, -2.5F, -2.5F, 5F, 5F, 5F), PartPose.ZERO);
        if (Boolean.getBoolean("os")) tail.addOrReplaceChild("os32", CubeListBuilder.create().texOffs(0, 1010).addBox(-2.5F, -2.5F, -2.5F, 5F, 5F, 5F), PartPose.ZERO);
        if (Boolean.getBoolean("os")) head.addOrReplaceChild("os33", CubeListBuilder.create().texOffs(0, 1010).addBox(-2.5F, -2.5F, -2.5F, 5F, 5F, 5F), PartPose.ZERO);
        if (Boolean.getBoolean("os")) body.addOrReplaceChild("os34", CubeListBuilder.create().texOffs(120, 1010).addBox(-2.5F, 8F, 16F, 5F, 5F, 5F), PartPose.ZERO);
        if (Boolean.getBoolean("os")) loin.addOrReplaceChild("os35", CubeListBuilder.create().texOffs(120, 1010).addBox(-2.5F, -2.5F, -2.5F, 5F, 5F, 5F), PartPose.ZERO);
        if (Boolean.getBoolean("os")) pelvis.addOrReplaceChild("os36", CubeListBuilder.create().texOffs(120, 1010).addBox(-2.5F, -2.5F, -2.5F, 5F, 5F, 5F), PartPose.ZERO);
        if (Boolean.getBoolean("os")) left_wing.addOrReplaceChild("os37", CubeListBuilder.create().texOffs(0, 1010).addBox(-2.5F, -2.5F, -2.5F, 5F, 5F, 5F), PartPose.ZERO);
        if (Boolean.getBoolean("os")) left_wing_tip.addOrReplaceChild("os38", CubeListBuilder.create().texOffs(0, 1010).addBox(-2.5F, -2.5F, -2.5F, 5F, 5F, 5F), PartPose.ZERO);
        if (Boolean.getBoolean("os")) left_front_leg.addOrReplaceChild("os39", CubeListBuilder.create().texOffs(240, 1010).addBox(-2.5F, -2.5F, -2.5F, 5F, 5F, 5F), PartPose.ZERO);
        if (Boolean.getBoolean("os")) left_front_leg_tip.addOrReplaceChild("os40", CubeListBuilder.create().texOffs(240, 1010).addBox(-2.5F, -2.5F, -2.5F, 5F, 5F, 5F), PartPose.ZERO);
        if (Boolean.getBoolean("os")) left_front_foot.addOrReplaceChild("os41", CubeListBuilder.create().texOffs(240, 1010).addBox(-2.5F, -2.5F, -2.5F, 5F, 5F, 5F), PartPose.ZERO);
        if (Boolean.getBoolean("os")) left_hind_leg.addOrReplaceChild("os42", CubeListBuilder.create().texOffs(360, 1010).addBox(-2.5F, -2.5F, -2.5F, 5F, 5F, 5F), PartPose.ZERO);
        if (Boolean.getBoolean("os")) left_hind_leg_tip.addOrReplaceChild("os43", CubeListBuilder.create().texOffs(360, 1010).addBox(-2.5F, -2.5F, -2.5F, 5F, 5F, 5F), PartPose.ZERO);
        if (Boolean.getBoolean("os")) left_hind_foot.addOrReplaceChild("os44", CubeListBuilder.create().texOffs(360, 1010).addBox(-2.5F, -2.5F, -2.5F, 5F, 5F, 5F), PartPose.ZERO);
        if (Boolean.getBoolean("os")) left_hind_hock.addOrReplaceChild("os45", CubeListBuilder.create().texOffs(360, 1010).addBox(-2.5F, -2.5F, -2.5F, 5F, 5F, 5F), PartPose.ZERO);
        if (Boolean.getBoolean("os")) left_shoulder.addOrReplaceChild("os46", CubeListBuilder.create().texOffs(240, 1010).addBox(-2.5F, -2.5F, -2.5F, 5F, 5F, 5F), PartPose.ZERO);
        if (Boolean.getBoolean("os")) right_wing.addOrReplaceChild("os47", CubeListBuilder.create().texOffs(0, 1010).addBox(-2.5F, -2.5F, -2.5F, 5F, 5F, 5F), PartPose.ZERO);
        if (Boolean.getBoolean("os")) right_wing_tip.addOrReplaceChild("os48", CubeListBuilder.create().texOffs(0, 1010).addBox(-2.5F, -2.5F, -2.5F, 5F, 5F, 5F), PartPose.ZERO);
        if (Boolean.getBoolean("os")) right_front_leg.addOrReplaceChild("os49", CubeListBuilder.create().texOffs(240, 1010).addBox(-2.5F, -2.5F, -2.5F, 5F, 5F, 5F), PartPose.ZERO);
        if (Boolean.getBoolean("os")) right_front_leg_tip.addOrReplaceChild("os50", CubeListBuilder.create().texOffs(240, 1010).addBox(-2.5F, -2.5F, -2.5F, 5F, 5F, 5F), PartPose.ZERO);
        if (Boolean.getBoolean("os")) right_front_foot.addOrReplaceChild("os51", CubeListBuilder.create().texOffs(240, 1010).addBox(-2.5F, -2.5F, -2.5F, 5F, 5F, 5F), PartPose.ZERO);
        if (Boolean.getBoolean("os")) right_hind_leg.addOrReplaceChild("os52", CubeListBuilder.create().texOffs(360, 1010).addBox(-2.5F, -2.5F, -2.5F, 5F, 5F, 5F), PartPose.ZERO);
        if (Boolean.getBoolean("os")) right_hind_leg_tip.addOrReplaceChild("os53", CubeListBuilder.create().texOffs(360, 1010).addBox(-2.5F, -2.5F, -2.5F, 5F, 5F, 5F), PartPose.ZERO);
        if (Boolean.getBoolean("os")) right_hind_foot.addOrReplaceChild("os54", CubeListBuilder.create().texOffs(360, 1010).addBox(-2.5F, -2.5F, -2.5F, 5F, 5F, 5F), PartPose.ZERO);
        if (Boolean.getBoolean("os")) right_hind_hock.addOrReplaceChild("os55", CubeListBuilder.create().texOffs(360, 1010).addBox(-2.5F, -2.5F, -2.5F, 5F, 5F, 5F), PartPose.ZERO);
        if (Boolean.getBoolean("os")) right_shoulder.addOrReplaceChild("os56", CubeListBuilder.create().texOffs(240, 1010).addBox(-2.5F, -2.5F, -2.5F, 5F, 5F, 5F), PartPose.ZERO);
        return LayerDefinition.create(mesh, 512, 1024);
    }
}
