package com.maniaccity.client;

import com.maniaccity.transit.*;
import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public final class BusRenderer extends EntityRenderer<BusEntity> {
    public BusRenderer(EntityRendererProvider.Context ctx){super(ctx);shadowRadius=1.4f;}
    @Override public ResourceLocation getTextureLocation(BusEntity bus){return BbCarMesh.get(bus.fleet().model).texture;}
    @Override public void render(BusEntity bus,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light){
        var mesh=BbCarMesh.get(bus.fleet().model);
        var mc=Minecraft.getInstance();boolean inside=mc.player!=null&&bus.hasPassenger(mc.player)&&mc.options.getCameraType().isFirstPerson();
        float door=Mth.lerp(partial,bus.oldDoor,bus.door),scale=BusFleet.SCALE;
        float spin=Mth.lerp(partial,bus.oldWheels,bus.wheels);
        pose.pushPose();pose.mulPose(Axis.YP.rotationDegrees(-Mth.rotLerp(partial,bus.yRotO,bus.getYRot())));pose.scale(scale,scale,scale);
        var solid=buffers.getBuffer(RenderType.entityCutoutNoCull(mesh.texture));
        BbCarMesh.draw(mesh.body,pose.last(),solid,light,true,255);
        for(int i=0;i<4;i++){
            var a=mesh.wheelCenter[i];pose.pushPose();pose.translate(a[0],a[1],a[2]);
            if(i<2)pose.mulPose(Axis.YP.rotationDegrees(Mth.clamp(-Mth.wrapDegrees(bus.getYRot()-bus.yRotO)*3,-25,25)));
            pose.mulPose(Axis.XP.rotation(spin));BbCarMesh.draw(mesh.wheels[i],pose.last(),solid,light,true,255);pose.popPose();
            drawDoor(pose,mesh,i,door,mesh.doors[i],solid,light,255);
        }
        int tint=inside?30:100;
        var glass=buffers.getBuffer(RenderType.entityTranslucent(mesh.texture));
        BbCarMesh.draw(mesh.glass,pose.last(),glass,light,true,tint);
        for(int i=0;i<4;i++)drawDoor(pose,mesh,i,door,mesh.doorGlass[i],glass,light,tint);
        if(!inside)for(var panel:mesh.routePanels)drawPanel(bus,panel,pose,buffers);
        pose.popPose();super.render(bus,yaw,partial,pose,buffers,light);
        if(!inside&&mc.player!=null&&bus.distanceToSqr(mc.player)<24*24&&(bus.doorsOpen()||mc.crosshairPickEntity==bus))
            renderNameTag(bus,bus.headsign(),pose,buffers,light);
    }
    private void drawPanel(BusEntity bus,BbCarMesh.RoutePanel panel,PoseStack pose,MultiBufferSource buffers){
        var font=Minecraft.getInstance().font;var name=bus.headsign().getVisualOrderText();
        var at=panel.at();pose.pushPose();pose.translate(at[0],at[1],at[2]);pose.mulPose(Axis.YP.rotationDegrees(panel.yaw()));
        float size=Math.min(.033f,(panel.width()-.06f)/Math.max(1,font.width(name)));
        pose.scale(size,-size,size);
        font.drawInBatch(name,-font.width(name)*.5f,-4,0xffffc35b,false,pose.last().pose(),buffers,net.minecraft.client.gui.Font.DisplayMode.NORMAL,0,LightTexture.FULL_BRIGHT);
        pose.popPose();
    }
    private static void drawDoor(PoseStack pose,BbCarMesh mesh,int i,float t,BbCarMesh.Part part,VertexConsumer buf,int light,int alpha){
        var a=mesh.hinges[i];var d=mesh.slide[i];pose.pushPose();
        pose.translate(a[0]+t*d[0],a[1]+t*d[1],a[2]+t*d[2]);pose.mulPose(Axis.YP.rotationDegrees(t*mesh.hingeAngle[i]));
        pose.translate(-a[0],-a[1],-a[2]);BbCarMesh.draw(part,pose.last(),buf,light,true,alpha);pose.popPose();
    }
}
