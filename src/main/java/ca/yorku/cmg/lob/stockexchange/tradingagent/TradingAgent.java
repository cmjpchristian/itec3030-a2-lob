package ca.yorku.cmg.lob.stockexchange.tradingagent;

import ca.yorku.cmg.lob.stockexchange.StockExchange;
import ca.yorku.cmg.lob.stockexchange.events.Event;
import ca.yorku.cmg.lob.stockexchange.events.NewsBoard;
import ca.yorku.cmg.lob.trader.Trader;

/**
 * Abstract trading agent that reacts to news via its strategy.
 * Implements INewsObserver for Observer pattern.
 */
public abstract class TradingAgent implements INewsObserver {

    protected ITradingStrategy strategy;
    protected Trader t;
    protected StockExchange exc;
    protected NewsBoard news;

    public TradingAgent(Trader t, StockExchange e, NewsBoard n, ITradingStrategy strategy) {
        this.t = t;
        this.exc = e;
        this.news = n;
        this.strategy = strategy;

        // Register this agent with the NewsBoard
        n.registerObserver(this);
    }

    @Override
    public void update(Event e) {
        // When an event is pushed, react using strategy
        reactToNews(e);
    }

    public void reactToNews(Event e) {
        strategy.actOnEvent(e, exc.getAccounts().getTraderAccount(t).getPosition(e.getSecrity().getTicker()),
                exc.getPrice(e.getSecrity().getTicker()));
    }

    protected abstract void actOnEvent(Event e, int pos, int price);
}