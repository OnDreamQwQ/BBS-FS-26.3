package mchorse.bbs_mod.cubic.render.vao;

import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.IndexType;

/** One real pose selection for the preserved draw and the Vitrail GPU snapshot. */
record BOBJDrawInputs(BOBJModelVAO owner, GpuBuffer positions, GpuBuffer normals, GpuBuffer uvs, GpuBuffer light,
    GpuBuffer indices, int count, BOBJGpuSkin skin, GpuBuffer palette)
{
    void draw(RenderPass pass)
    {
        if (IrisModelBuffers.tryDraw(pass, this.positions, this.normals, this.uvs, this.indices, this.count)) return;
        pass.setVertexBuffer(ModelVAOPipeline.BINDUNG_POSITION, this.positions.slice());
        pass.setVertexBuffer(ModelVAOPipeline.BINDUNG_NORMALE, this.normals.slice());
        pass.setVertexBuffer(ModelVAOPipeline.BINDUNG_LICHT, this.light.slice());
        pass.setVertexBuffer(ModelVAOPipeline.BINDUNG_UV0, this.uvs.slice());
        if (this.skin != null) this.skin.bind(pass);
        if (this.indices != null)
        {
            pass.setIndexBuffer(this.indices, IndexType.INT);
            pass.drawIndexed(this.count, 1, 0, 0, 0);

            if (mchorse.bbs_mod.forms.ItemProbe.einmal("bobj-draw-idx-" + this.count))
            {
                mchorse.bbs_mod.forms.ItemProbe.zeile("draw src=bobj verts=" + this.count + " idx=" + this.count + " tex=unbound");
            }
        }
        else
        {
            pass.draw(this.count, 1, 0, 0);

            if (mchorse.bbs_mod.forms.ItemProbe.einmal("bobj-draw-noidx-" + this.count))
            {
                mchorse.bbs_mod.forms.ItemProbe.zeile("draw src=bobj verts=" + this.count + " idx=none tex=unbound quads=" + (this.count / 4));
            }
        }
    }

}
