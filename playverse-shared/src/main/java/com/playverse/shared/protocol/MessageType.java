package com.playverse.shared.protocol;

/**
 * Every message on the wire is a JSON object with a "type" field holding one of these names.
 * The same messages are used over the TCP socket (one JSON object per line)
 * and over the WebSocket (one JSON object per text frame).
 */
public enum MessageType {

    // ---- client -> server ----
    /** {name, color} introduce yourself. Must be the first message. */
    HELLO,
    /** {} ask for the list of public rooms waiting for players. */
    LIST_ROOMS,
    /** {game, bots, difficulty, rounds, isPublic} open a new room and become its host. */
    CREATE_ROOM,
    /** {game, bots, difficulty, rounds} private room with bots that starts straight away. */
    QUICK_PLAY,
    /** {code} join a room by its 5-letter code. */
    JOIN_ROOM,
    /** {} leave the current room. */
    LEAVE_ROOM,
    /** {game?, difficulty?, rounds?, isPublic?} host changes the room settings. */
    ROOM_SETTINGS,
    /** {} host adds a computer player. */
    ADD_BOT,
    /** {playerId} host removes a player or bot from the lobby. */
    REMOVE_PLAYER,
    /** {} host starts the match. */
    START_MATCH,
    /** {} host starts another match with the same players. */
    REMATCH,
    /** {} host takes everyone back to the lobby after a match (to change game or settings). */
    BACK_TO_LOBBY,
    /** {move:{...}} a paper-game move: {cell} | {orient, index} | {number}. */
    MOVE,
    /** {vx, vy} flick your pen with this velocity (physics games). */
    FLICK,
    /** {text} send a chat message to the room. */
    CHAT,
    /** {} reply to PING. */
    PONG,
    /** {} pause solo game timer and bot thinking. */
    PAUSE,
    /** {} resume solo game timer and bot thinking. */
    RESUME,

    // ---- server -> client ----
    /** {playerId, name, color, tcpPort} handshake accepted. */
    WELCOME,
    /** {rooms:[...]} public rooms. */
    ROOM_LIST,
    /** {room:{...}} full room snapshot (players, settings, status). */
    ROOM,
    /** {state:{...}} full game snapshot, personalised for the receiver. */
    STATE,
    /** {t, bodies:[{id,owner,x,y,a,out}], hits?:[{x,y,i}]} physics animation frame, sent ~30 times a second while pens move. */
    FRAME,
    /** {kind, text, playerId?} something happened worth a toast. */
    EVENT,
    /** {from, name, color, text, at} chat line. */
    CHAT_MESSAGE,
    /** {standings:[...], winnerIds:[...]} the match ended. */
    MATCH_OVER,
    /** {} you are no longer in a room. */
    LEFT_ROOM,
    /** {code, message} the last request was refused. */
    ERROR,
    /** {t} heartbeat; reply with PONG. */
    PING
}
