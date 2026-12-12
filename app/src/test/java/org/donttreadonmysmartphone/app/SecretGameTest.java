package org.donttreadonmysmartphone.app;

import java.util.Random;
import org.junit.Test;
import static org.junit.Assert.*;

public class SecretGameTest {
    private SecretGame game(){return new SecretGame(new Random(1));}
    @Test public void playerWinAndReset(){
        SecretGame g=game();assertTrue(g.play(0,'X'));assertTrue(g.play(3,'O'));assertTrue(g.play(1,'X'));assertTrue(g.play(4,'O'));assertTrue(g.play(2,'X'));
        assertEquals('X',g.winner());assertEquals(1,g.playerWins());assertArrayEquals(new int[]{0,1,2},g.winning());assertFalse(g.play(5,'O'));
        g.reset();assertEquals(1,g.playerWins());assertEquals('X',g.turn());assertFalse(g.finished());assertEquals(' ',g.at(0));
    }
    @Test public void robotTakesWin(){
        SecretGame g=game();g.play(0,'X');g.play(3,'O');g.play(1,'X');g.play(4,'O');g.play(8,'X');
        assertEquals(5,g.robotMove());assertEquals('O',g.winner());assertEquals(1,g.robotWins());
    }
    @Test public void blocksAtMediumProbability(){
        Random r=new Random(){@Override public float nextFloat(){return 0.1f;}};
        SecretGame g=new SecretGame(r);g.play(0,'X');g.play(4,'O');g.play(1,'X');assertEquals(2,g.robotMove());
    }
    @Test public void mediumCanMissBlock(){
        Random r=new Random(){@Override public float nextFloat(){return 0.99f;}@Override public int nextInt(int n){return n-1;}};
        SecretGame g=new SecretGame(r);g.play(0,'X');g.play(4,'O');g.play(1,'X');assertEquals(8,g.robotMove());assertTrue(g.play(2,'X'));assertEquals('X',g.winner());
    }
    @Test public void drawAndIllegalMoves(){
        SecretGame g=game();assertFalse(g.play(-1,'X'));assertFalse(g.play(0,'O'));assertEquals(-1,g.robotMove());
        int[] seq={0,1,2,4,3,5,7,6,8};for(int i=0;i<seq.length;i++)assertTrue(g.play(seq[i],i%2==0?'X':'O'));
        assertTrue(g.finished());assertEquals(' ',g.winner());assertEquals(1,g.draws());assertEquals(-1,g.robotMove());
    }
    @Test public void robotNeverOverwritesOrPlaysAfterFinish(){
        for(int seed=0;seed<300;seed++){SecretGame g=new SecretGame(new Random(seed));while(!g.finished()){
            int i=0;while(g.at(i)!=' ')i++;assertTrue(g.play(i,'X'));if(!g.finished()){int move=g.robotMove();assertTrue(move>=0&&move<9);assertEquals('O',g.at(move));}
        }assertEquals(-1,g.robotMove());assertEquals(1,g.playerWins()+g.robotWins()+g.draws());}
    }
}
