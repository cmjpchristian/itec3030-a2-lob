package ca.yorku.cmg.lob.stockexchange.tradingagent;

import ca.yorku.cmg.lob.trader.Trader;
import ca.yorku.cmg.lob.stockexchange.StockExchange;
import ca.yorku.cmg.lob.stockexchange.events.NewsBoard;
import ca.yorku.cmg.lob.stockexchange.events.Event;
import ca.yorku.cmg.lob.stockexchange.events.GoodNews;
import ca.yorku.cmg.lob.stockexchange.events.BadNews;
import ca.yorku.cmg.lob.tradestandards.IOrder;
import ca.yorku.cmg.lob.orderbook.Bid;
import ca.yorku.cmg.lob.orderbook.Ask;
/**
 * Trading agent that reacts more aggressively to news.
 */
public class TradingAgentAggressive extends TradingAgent {

    public TradingAgentAggressive(Trader t, StockExchange e, NewsBoard n, ITradingStrategy strategy) {
        super(t, e, n, strategy);
    }

    @Override
    public void actOnEvent(Event e, int pos, int price) {
        // your existing reaction code
    }
}