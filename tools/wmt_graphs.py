# Generate small ONNX graphs. External tensor layouts use the two pinned FSMT safetensors headers.
from pathlib import Path
import json
from onnx import helper as H, TensorProto as T
root=Path(__file__).resolve().parents[1]
out=root/"src/main/resources/wmt"
def build(pair,dec,layout):
    nodes,inputs,init=[],[],{}
    def op(kind,*args,n=1,**kw):
        outputs=[f"v{len(nodes)}_{i}" for i in range(n)]
        nodes.append(H.make_node(kind,args,outputs,**kw))
        return outputs[0] if n==1 else outputs
    def arg(name,dtype,shape):
        inputs.append(H.make_tensor_value_info(name,dtype,shape))
        return name
    def const(name,values,dt=T.INT64):
        init[name]=H.make_tensor(name,dt,[len(values)],values)
        return name
    def weight(name):
        if name in init:return name
        offset,size,dims,dtype=layout[name]
        t=T(name=name,data_type=dtype,dims=dims,data_location=T.EXTERNAL)
        for k,v in dict(location=pair+".bin",offset=offset,length=size).items():
            t.external_data.add(key=k,value=str(v))
        init[name]=t
        return name
    def linear(x,p,bias=True):
        w=p+".weight"
        a,sc,z=op("DynamicQuantizeLinear",x,n=3)
        dot=op("MatMulInteger",a,op("Transpose",weight(w),perm=[1,0]),z)
        y=op("Mul",op("Cast",dot,to=T.FLOAT),op("Mul",sc,weight(w+".scale")))
        return op("Add",y,weight(p+".bias")) if bias else y
    def norm(x,res,p):
        return op("LayerNormalization",op("Add",x,res),weight(p+".weight"),weight(p+".bias"),epsilon=1e-5)
    def attn(x,kv,p,causal=False):
        def heads(v,proj,order):
            return op("Transpose",op("Reshape",linear(v,p+"."+proj+"_proj"),"split"),perm=order)
        q=heads(x,"q",[1,0,2])
        k=heads(kv,"k",[1,2,0])
        v=heads(kv,"v",[1,0,2])
        scores=op("Mul",op("MatMul",q,k),"scale")
        if causal:scores=op("Add",scores,"mask")
        a=op("MatMul",op("Softmax",scores,axis=-1),v)
        a=op("Reshape",op("Transpose",a,perm=[1,0,2]),"merge")
        return norm(x,linear(a,p+".out_proj"),p+"_layer_norm")
    const("split",[-1,16,64]);const("merge",[-1,1024])
    const("scale",[0.125],T.FLOAT);const("embedscale",[32.],T.FLOAT)
    ids=arg("ids",T.INT64,["seq"])
    pos=arg("positions",T.INT64,["seq"])
    if dec:
        arg("mask",T.FLOAT,["seq","seq"])
        arg("hidden",T.FLOAT,["src",1024])
    base="model."+("decoder" if dec else "encoder")
    emb=base+(".output_projection.weight" if dec else ".embed_tokens.weight")
    x=op("Cast",op("Gather",weight(emb),ids),to=T.FLOAT)
    s=op("Reshape",op("Gather",weight(emb+".scale"),ids),const("col",[-1,1]))
    x=op("Add",op("Mul",op("Mul",x,s),"embedscale"),op("Gather",weight(base+".embed_positions.weight"),pos))
    for i in range(6):
        p=f"{base}.layers.{i}"
        x=attn(x,x,p+".self_attn",dec)
        if dec:x=attn(x,"hidden",p+".encoder_attn")
        x=norm(x,linear(op("Relu",linear(x,p+".fc1")),p+".fc2"),p+".final_layer_norm")
    dims=["seq",1024]
    if dec:
        x=linear(op("Gather",x,const("last",[-1])),base+".output_projection",False)
        dims=[1,layout[emb][2][0]]
    graph=H.make_graph(nodes,base,inputs,[H.make_tensor_value_info(x,T.FLOAT,dims)],list(init.values()))
    model=H.make_model(graph,opset_imports=[H.make_opsetid("",17)],ir_version=9)
    (out/(pair+("-decoder.onnx" if dec else "-encoder.onnx"))).write_bytes(model.SerializeToString())

for pair in ["en-ru","ru-en"]:
    header=json.loads((root/"tools"/(pair+".header")).read_text())
    layout={}
    offset=0
    with (out/(pair+".layout")).open("w") as f:
        for name,t in sorted(header.items(),key=lambda i:i[1].get("data_offsets",[0])[0]):
            if name=="__metadata__":continue
            dims=t["shape"]
            start,end=t["data_offsets"]
            quant=len(dims)==2 and "embed_positions" not in name
            size=(end-start)//4 if quant else end-start
            print(start+29960,end-start,dims[1] if quant else 0,file=f)
            layout[name]=(offset,size,dims,T.INT8 if quant else T.FLOAT)
            offset+=size
            if quant:
                layout[name+".scale"]=(offset,4*dims[0],[dims[0]],T.FLOAT)
                offset+=4*dims[0]
    print(pair,offset)
    for dec in [False,True]:build(pair,dec,layout)
