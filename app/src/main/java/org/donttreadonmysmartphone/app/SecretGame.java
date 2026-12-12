package org.donttreadonmysmartphone.app;

import java.util.Random;

// Original Easter Egg concept and algorithm: Bobby Dias.
// Pure Java rules, deliberately beatable medium opponent.
final class SecretGame {
    static final char EMPTY=' ', X='X', O='O';
    private static final int[][] LINES={{0,1,2},{3,4,5},{6,7,8},{0,3,6},{1,4,7},{2,5,8},{0,4,8},{2,4,6}};
    private final char[] board=new char[9];
    private final Random random;
    private char turn=X;
    private int playerWins, robotWins, draws;
    private int[] winning;
    SecretGame(Random random){this.random=random;reset();}
    void reset(){java.util.Arrays.fill(board,EMPTY);turn=X;winning=null;}
    char at(int index){return board[index];}
    char turn(){return turn;}
    int playerWins(){return playerWins;}
    int robotWins(){return robotWins;}
    int draws(){return draws;}
    int[] winning(){return winning==null?new int[0]:winning.clone();}
    char winner(){return winning==null?EMPTY:board[winning[0]];}
    boolean full(){for(char c:board)if(c==EMPTY)return false;return true;}
    boolean finished(){return winning!=null||full();}
    boolean play(int index,char mark){
        if(index<0||index>=9||finished()||mark!=turn||board[index]!=EMPTY)return false;
        board[index]=mark;
        for(int[] line:LINES)if(board[line[0]]==mark&&board[line[1]]==mark&&board[line[2]]==mark){winning=line;break;}
        if(winning!=null){if(mark==X)playerWins++;else robotWins++;}
        else if(full())draws++;
        turn=mark==X?O:X;
        return true;
    }
    private int decisive(char mark){
        for(int i=0;i<9;i++)if(board[i]==EMPTY){
            for(int[] line:LINES){
                int matches=0;boolean contains=false;
                for(int cell:line){if(cell==i)contains=true;else if(board[cell]==mark)matches++;}
                if(contains&&matches==2)return i;
            }
        }
        return -1;
    }
    int robotMove(){
        if(finished()||turn!=O)return -1;
        int choice=decisive(O);
        if(choice<0){
            int block=decisive(X);
            if(block>=0&&random.nextFloat()<0.85f)choice=block;
            else if(board[4]==EMPTY&&random.nextFloat()<0.65f)choice=4;
            else {
                int[] free=new int[9];int count=0;
                for(int i=0;i<9;i++)if(board[i]==EMPTY)free[count++]=i;
                choice=free[random.nextInt(count)];
            }
        }
        return play(choice,O)?choice:-1;
    }
}
