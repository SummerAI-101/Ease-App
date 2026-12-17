package com.healthdiary.app.util

internal object SubjectPromptPlan {
    fun mainComponent(alpha: IntArray,w: Int,h: Int): BooleanArray {
        require(alpha.size==w*h)
        val seen=BooleanArray(alpha.size);val queue=IntArray(alpha.size)
        var best=IntArray(0);var bestScore=0.0
        for(start in alpha.indices) {
            if(seen[start] || alpha[start]<128) continue
            var head=0;var tail=1;queue[0]=start;seen[start]=true;var score=0.0
            while(head<tail) {
                val i=queue[head++];val x=i%w;val y=i/w
                val dx=(x+.5)/w*2-1;val dy=(y+.5)/h*2-1
                score+=1/(1+2*(dx*dx+dy*dy))
                fun visit(j: Int) { if(!seen[j] && alpha[j]>=128) { seen[j]=true;queue[tail++]=j } }
                if(x>0) visit(i-1);if(x+1<w) visit(i+1)
                if(y>0) visit(i-w);if(y+1<h) visit(i+w)
            }
            if(score>bestScore) { bestScore=score;best=queue.copyOf(tail) }
        }
        return BooleanArray(alpha.size).also { result -> best.forEach { result[it]=true } }
    }

}
